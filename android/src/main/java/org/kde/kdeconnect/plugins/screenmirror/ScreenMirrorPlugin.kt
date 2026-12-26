/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenmirror

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.helpers.NotificationHelper
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect_tp.R

@LoadablePlugin
class ScreenMirrorPlugin : Plugin() {
    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_screenmirror)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_screenmirror_desc)

    override val supportedPacketTypes: Array<String> = arrayOf(PACKET_TYPE_SCREENMIRROR_REQUEST)
    override val outgoingPacketTypes: Array<String> = arrayOf(PACKET_TYPE_SCREENMIRROR_FRAME, PACKET_TYPE_SCREENMIRROR_STATUS)

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_SCREENMIRROR_REQUEST) return false
        when (np.getString("action", "")) {
            "start" -> {
                Log.i(TAG, "Received screen mirror start request from ${device.deviceId}")
                val intent = Intent(context, ScreenMirrorActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(ScreenMirrorService.EXTRA_DEVICE_ID, device.deviceId)
                }

                // Always post a high-priority notification so Android 10+/OEM ROMs
                // never silently block the screen capture prompt from the background.
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_NOTIFICATION_ID,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notification = NotificationCompat.Builder(context, NotificationHelper.Channels.HIGHPRIORITY)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setColor(NotificationHelper.syncColor(context))
                    .setContentTitle("Screen Mirror Request")
                    .setContentText("Tap Allow to share your screen with ${device.name}")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_CALL)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setAutoCancel(true)
                    .setContentIntent(pendingIntent)
                    .setFullScreenIntent(pendingIntent, true)
                    .addAction(0, "Allow", pendingIntent)
                    .build()
                val nm = context.getSystemService(android.app.NotificationManager::class.java)
                nm?.notify(REQUEST_NOTIFICATION_ID, notification)

                val status = NetworkPacket(PACKET_TYPE_SCREENMIRROR_STATUS).apply {
                    this["status"] = "waiting"
                    this["message"] = "Check your phone notification or prompt to allow screen mirroring."
                }
                device.sendPacket(status)

                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "Direct startActivity blocked; relying on notification: ${e.message}")
                }
            }
            "stop" -> {
                context.getSystemService(android.app.NotificationManager::class.java)?.cancel(REQUEST_NOTIFICATION_ID)
                context.stopService(Intent(context, ScreenMirrorService::class.java))
            }
        }
        return true
    }

    override fun onDestroy() {
        context.getSystemService(android.app.NotificationManager::class.java)?.cancel(REQUEST_NOTIFICATION_ID)
        context.stopService(Intent(context, ScreenMirrorService::class.java))
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenMirrorPlugin"
        const val REQUEST_NOTIFICATION_ID = 9483
        const val PACKET_TYPE_SCREENMIRROR_REQUEST = "kdeconnect.screenmirror.request"
        const val PACKET_TYPE_SCREENMIRROR_FRAME = "kdeconnect.screenmirror.frame"
        const val PACKET_TYPE_SCREENMIRROR_STATUS = "kdeconnect.screenmirror.status"
    }
}
