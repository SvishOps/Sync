/*
 * SPDX-FileCopyrightText: 2014 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.util.Log
import org.kde.kdeconnect.extensions.getParcelableExtraCompat

class KdeConnectBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Log.e("KdeConnect", "Broadcast event: "+intent.getAction());

        val action = intent.action

        when (action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Log.i("KdeConnect", "MyUpdateReceiver")
                BackgroundService.Start(context)
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                Log.i("KdeConnect", "KdeConnectBroadcastReceiver")
                BackgroundService.Start(context)
            }

            WifiManager.SUPPLICANT_CONNECTION_CHANGE_ACTION, WifiManager.WIFI_STATE_CHANGED_ACTION, ConnectivityManager.CONNECTIVITY_ACTION -> {
                Log.i("KdeConnect", "Connection state changed, trying to connect")
                BackgroundService.ForceRefreshConnections(context)
            }

            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                val service = BackgroundService.instance
                when (state) {
                    BluetoothAdapter.STATE_ON -> {
                        Log.i("KdeConnect", "Bluetooth turned ON, waking Sync")
                        if (service != null) {
                            service.getBluetoothLinkProvider()?.onBluetoothStateChanged(true)
                        } else {
                            BackgroundService.ForceRefreshConnections(context)
                        }
                    }
                    BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                        service?.getBluetoothLinkProvider()?.onBluetoothStateChanged(false)
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                Log.i("KdeConnect", "Bluetooth ACL connected, waking Sync")
                val service = BackgroundService.instance
                val device = intent.getParcelableExtraCompat<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                if (service != null && device != null) {
                    service.getBluetoothLinkProvider()?.onAclConnected(device)
                } else {
                    BackgroundService.ForceRefreshConnections(context)
                }
            }

            Intent.ACTION_SCREEN_ON -> {
                BackgroundService.ForceRefreshConnections(context)
            }

            else -> Log.i("BroadcastReceiver", "Ignoring broadcast event: ${intent.action}")
        }
    }
}
