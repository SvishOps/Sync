/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenmirror

import android.content.Intent
import org.kde.kdeconnect.NetworkPacket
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
                val intent = Intent(context, ScreenMirrorActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(ScreenMirrorService.EXTRA_DEVICE_ID, device.deviceId)
                }
                context.startActivity(intent)
            }
            "stop" -> {
                context.stopService(Intent(context, ScreenMirrorService::class.java))
            }
        }
        return true
    }

    override fun onDestroy() {
        context.stopService(Intent(context, ScreenMirrorService::class.java))
        super.onDestroy()
    }

    companion object {
        const val PACKET_TYPE_SCREENMIRROR_REQUEST = "kdeconnect.screenmirror.request"
        const val PACKET_TYPE_SCREENMIRROR_FRAME = "kdeconnect.screenmirror.frame"
        const val PACKET_TYPE_SCREENMIRROR_STATUS = "kdeconnect.screenmirror.status"
    }
}
