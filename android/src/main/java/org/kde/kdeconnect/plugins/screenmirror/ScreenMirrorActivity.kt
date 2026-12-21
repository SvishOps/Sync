/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenmirror

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.NetworkPacket

class ScreenMirrorActivity : ComponentActivity() {
    private var deviceId: String? = null

    private fun sendStatus(status: String, message: String? = null) {
        val id = deviceId ?: return
        val np = NetworkPacket(ScreenMirrorPlugin.PACKET_TYPE_SCREENMIRROR_STATUS).apply {
            this["status"] = status
            if (!message.isNullOrEmpty()) {
                this["message"] = message
            }
        }
        KdeConnect.getInstance().getDevice(id)?.sendPacket(np)
    }

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        getSystemService(NotificationManager::class.java)?.cancel(ScreenMirrorPlugin.REQUEST_NOTIFICATION_ID)
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            sendStatus("started")
            val serviceIntent = Intent(this, ScreenMirrorService::class.java).apply {
                putExtra(ScreenMirrorService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenMirrorService.EXTRA_DATA, result.data)
                putExtra(ScreenMirrorService.EXTRA_DEVICE_ID, deviceId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } else {
            sendStatus("denied", "Screen mirroring permission was declined on your phone.")
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getSystemService(NotificationManager::class.java)?.cancel(ScreenMirrorPlugin.REQUEST_NOTIFICATION_ID)
        deviceId = intent.getStringExtra(ScreenMirrorService.EXTRA_DEVICE_ID)
        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        captureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }
}
