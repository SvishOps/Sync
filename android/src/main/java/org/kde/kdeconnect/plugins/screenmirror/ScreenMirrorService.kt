/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenmirror

import android.app.Activity
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.helpers.NotificationHelper
import org.kde.kdeconnect_tp.R
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class ScreenMirrorService : Service() {
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var deviceId: String? = null
    private val isSending = AtomicBoolean(false)
    private var lastFrameMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            releaseCapture()
            stopSelf()
            return START_NOT_STICKY
        }

        val stopIntent = Intent(this, ScreenMirrorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationHelper.Channels.DEFAULT)
            .setContentTitle(getString(R.string.kde_connect))
            .setContentText(getString(R.string.pref_plugin_screenmirror_desc))
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(NotificationHelper.syncColor(this))
            .setOngoing(true)
            .addAction(0, getString(R.string.cancel), stopPendingIntent)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        } catch (e: IllegalStateException) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        deviceId = intent?.getStringExtra(EXTRA_DEVICE_ID)

        if (resultCode != Activity.RESULT_OK || data == null || deviceId.isNullOrEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        startCapture(resultCode, data)
        return START_NOT_STICKY
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        releaseCapture()

        val metrics = DisplayMetrics()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)

        val safeWidth = metrics.widthPixels.coerceAtLeast(1)
        val safeHeight = metrics.heightPixels.coerceAtLeast(1)
        val targetWidth = 720
        val targetHeight = (safeHeight * (targetWidth.toFloat() / safeWidth)).toInt().coerceAtLeast(360)
        val density = metrics.densityDpi

        handlerThread = HandlerThread("SyncScreenMirror").apply { start() }
        bgHandler = Handler(handlerThread!!.looper)

        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = projectionManager.getMediaProjection(resultCode, data)
        if (projection == null) {
            releaseCapture()
            stopSelf()
            return
        }
        mediaProjection = projection
        val cb = object : MediaProjection.Callback() {
            override fun onStop() {
                releaseCapture()
                stopSelf()
            }
        }
        projectionCallback = cb
        projection.registerCallback(cb, bgHandler)

        imageReader = ImageReader.newInstance(targetWidth, targetHeight, PixelFormat.RGBA_8888, 2)
        imageReader?.setOnImageAvailableListener({ reader ->
            val now = System.currentTimeMillis()
            if (now - lastFrameMs < 50 || !isSending.compareAndSet(false, true)) {
                reader.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            lastFrameMs = now
            try {
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                image.use { img ->
                    val plane = img.planes[0]
                    val rowStride = plane.rowStride
                    val pixelStride = plane.pixelStride
                    val rowPadding = rowStride - pixelStride * targetWidth
                    val bitmap = Bitmap.createBitmap(
                        targetWidth + rowPadding / pixelStride,
                        targetHeight,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.copyPixelsFromBuffer(plane.buffer)
                    val cropped = if (rowPadding > 0) {
                        Bitmap.createBitmap(bitmap, 0, 0, targetWidth, targetHeight).also { bitmap.recycle() }
                    } else {
                        bitmap
                    }
                    val baos = ByteArrayOutputStream()
                    cropped.compress(Bitmap.CompressFormat.JPEG, 65, baos)
                    cropped.recycle()
                    val bytes = baos.toByteArray()
                    val np = NetworkPacket(ScreenMirrorPlugin.PACKET_TYPE_SCREENMIRROR_FRAME)
                    np.payload = NetworkPacket.Payload(bytes)
                    deviceId?.let { id ->
                        KdeConnect.getInstance().getDevice(id)?.sendPacket(np)
                    }
                }
            } finally {
                isSending.set(false)
            }
        }, bgHandler)

        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "SyncScreenMirror",
            targetWidth,
            targetHeight,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            bgHandler
        )
    }

    @Synchronized
    private fun releaseCapture() {
        try {
            virtualDisplay?.release()
        } catch (_: Throwable) {
        } finally {
            virtualDisplay = null
        }
        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Throwable) {
        } finally {
            imageReader = null
        }
        try {
            projectionCallback?.let { cb -> mediaProjection?.unregisterCallback(cb) }
            mediaProjection?.stop()
        } catch (_: Throwable) {
        } finally {
            projectionCallback = null
            mediaProjection = null
        }
        try {
            handlerThread?.quitSafely()
        } catch (_: Throwable) {
        } finally {
            handlerThread = null
            bgHandler = null
        }
        isSending.set(false)
    }

    override fun onDestroy() {
        releaseCapture()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "data"
        const val EXTRA_DEVICE_ID = "device_id"
        const val ACTION_STOP = "org.kde.kdeconnect.plugins.screenmirror.STOP"
        private const val NOTIFICATION_ID = 9482
    }
}
