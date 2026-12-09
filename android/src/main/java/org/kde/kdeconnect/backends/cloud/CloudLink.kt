/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.backends.cloud

import android.content.Context
import org.kde.kdeconnect.Device
import org.kde.kdeconnect.DeviceInfo
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.backends.BaseLink

class CloudLink(
    context: Context,
    override val deviceInfo: DeviceInfo,
    private val provider: CloudLinkProvider,
    private val serverUrl: String
) : BaseLink(context, provider) {

    override val name: String = "Sync Cloud"

    fun deliverPacket(np: NetworkPacket) {
        packetReceived(np)
    }

    override fun sendPacket(
        np: NetworkPacket,
        callback: Device.SendPacketStatusCallback,
        sendPayloadFromSameThread: Boolean
    ): Boolean {
        val ok = provider.sendPacketToDevice(deviceId, np)
        if (ok) {
            callback.onSuccess()
        } else {
            callback.onFailure(IllegalStateException("Sync Cloud WebSocket is not connected"))
        }
        return ok
    }
}
