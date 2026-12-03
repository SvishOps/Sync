/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.helpers

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.ui.SettingsFragment
import java.io.IOException
import java.security.MessageDigest
import java.security.cert.Certificate
import java.util.concurrent.ConcurrentHashMap

data class QrPairingPayload(
    val version: Int,
    val id: String,
    val name: String,
    val ip: String,
    val port: Int,
    val bt: String?,
    val cert: String
) {
    companion object {
        fun parse(rawJson: String): QrPairingPayload? {
            return try {
                val obj = JSONObject(rawJson.trim())
                val v = obj.optInt("v", -1)
                if (v != 1) return null
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", id).trim()
                val ip = obj.optString("ip", "").trim()
                val port = obj.optInt("port", -1)
                val cert = obj.optString("cert", "").trim().lowercase()
                val btRaw = if (obj.isNull("bt")) null else obj.optString("bt", "").trim().ifEmpty { null }

                if (id.isEmpty() || ip.isEmpty() || port !in 1..65535 || cert.length != 64) {
                    return null
                }
                if (!cert.all { it in '0'..'9' || it in 'a'..'f' }) {
                    return null
                }
                QrPairingPayload(v, id, name, ip, port, btRaw, cert)
            } catch (e: Exception) {
                Log.w("QrPairingManager", "Failed to parse QR payload: ${e.message}")
                null
            }
        }
    }
}

object QrPairingManager {
    private const val TAG = "QrPairingManager"
    private val pendingPins = ConcurrentHashMap<String, String>()
    private val callbacks = ConcurrentHashMap<String, (Result<Unit>) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.IO)

    fun sha256Hex(cert: Certificate): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun hasPendingPin(deviceId: String): Boolean = pendingPins.containsKey(deviceId)

    fun verifyPeerCertificate(deviceId: String, cert: Certificate): Boolean {
        val expected = pendingPins[deviceId] ?: return true
        val actual = sha256Hex(cert)
        if (!actual.equals(expected, ignoreCase = true)) {
            Log.e(TAG, "TLS certificate mismatch for $deviceId: expected=$expected actual=$actual")
            pendingPins.remove(deviceId)
            notifyResult(deviceId, Result.failure(SecurityException("TLS certificate fingerprint mismatch")))
            return false
        }
        return true
    }

    fun onLinkEstablished(context: Context, deviceId: String) {
        if (pendingPins.remove(deviceId) == null) return
        mainHandler.post {
            try {
                val device = KdeConnect.getInstance().getDevice(deviceId)
                if (device != null && !device.isPaired) {
                    device.acceptPairing()
                    if (!device.isPaired) {
                        device.requestPairing()
                    }
                }
                notifyResult(deviceId, Result.success(Unit))
            } catch (e: Exception) {
                notifyResult(deviceId, Result.failure(e))
            }
        }
    }

    private fun notifyResult(deviceId: String, result: Result<Unit>) {
        val cb = callbacks.remove(deviceId) ?: return
        mainHandler.post { cb(result) }
    }

    fun initiateQrPairing(
        context: Context,
        payload: QrPairingPayload,
        onResult: (Result<Unit>) -> Unit
    ) {
        pendingPins[payload.id] = payload.cert
        callbacks[payload.id] = onResult

        scope.launch {
            val service = BackgroundService.instance
            val lanProvider = service?.getLanLinkProvider()
            val btProvider = service?.getBluetoothLinkProvider()

            // Primary: Direct Wi-Fi TCP connection with 2s timeout
            val wifiConnected = lanProvider?.connectDirect(payload.ip, payload.port, payload.id, 2000) == true
            if (wifiConnected) {
                return@launch
            }

            // Fallback: Bluetooth RFCOMM if Wi-Fi failed/timed out and BT MAC is present
            if (!payload.bt.isNullOrEmpty() && btProvider != null) {
                Log.i(TAG, "Wi-Fi direct connect failed/timed out; falling back to Bluetooth ${payload.bt}")
                PreferenceManager.getDefaultSharedPreferences(context).edit {
                    putBoolean(SettingsFragment.KEY_BLUETOOTH_ENABLED, true)
                }
                btProvider.onStart()
                val btOk = btProvider.connectToMac(payload.bt)
                if (btOk) {
                    return@launch
                }
            }

            pendingPins.remove(payload.id)
            notifyResult(
                payload.id,
                Result.failure(IOException("Unable to reach ${payload.name} at ${payload.ip}:${payload.port}. Ensure both devices share Wi-Fi and PC firewall allows TCP/UDP 1714–1764."))
            )
        }
    }
}
