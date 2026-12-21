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

                val hasLan = ip.isNotEmpty()
                val hasBt = !btRaw.isNullOrEmpty()
                if (id.isEmpty() || (!hasLan && !hasBt) || (hasLan && port !in 1..65535) || cert.length != 64) {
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
    private const val PAIRING_TIMEOUT_MS = 10_000L
    private val pendingPins = ConcurrentHashMap<String, String>()
    private val pendingPayloads = ConcurrentHashMap<String, QrPairingPayload>()
    private val callbacks = ConcurrentHashMap<String, (Result<Unit>) -> Unit>()
    private val timeoutRunnables = ConcurrentHashMap<String, Runnable>()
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
        pendingPayloads.remove(deviceId)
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

    fun onConnectionFailed(deviceId: String, reason: String) {
        pendingPayloads.remove(deviceId)
        if (pendingPins.remove(deviceId) == null) return
        notifyResult(deviceId, Result.failure(IOException(reason)))
    }

    fun onBluetoothConnectFailed(macAddress: String) {
        val entry = pendingPayloads.entries.firstOrNull { it.value.bt.equals(macAddress, ignoreCase = true) } ?: return
        val payload = entry.value
        if (payload.ip.isEmpty()) {
            onConnectionFailed(payload.id, "Bluetooth connection to ${payload.name} failed")
            return
        }
        Log.i(TAG, "Bluetooth QR pairing to ${payload.bt} failed; falling back to LAN/WireGuard ${payload.ip}:${payload.port}")
        scope.launch {
            val lanProvider = BackgroundService.instance?.getLanLinkProvider()
            val wifiConnected = lanProvider?.connectDirect(payload.ip, payload.port, payload.id, 4000) == true
            if (!wifiConnected && pendingPins.containsKey(payload.id)) {
                onConnectionFailed(
                    payload.id,
                    "Bluetooth and Wi-Fi connection to ${payload.name} (${payload.ip}:${payload.port}) failed."
                )
            }
        }
    }

    fun cancelQrPairing(deviceId: String) {
        pendingPayloads.remove(deviceId)
        pendingPins.remove(deviceId)
        callbacks.remove(deviceId)
        timeoutRunnables.remove(deviceId)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun notifyResult(deviceId: String, result: Result<Unit>) {
        timeoutRunnables.remove(deviceId)?.let { mainHandler.removeCallbacks(it) }
        val cb = callbacks.remove(deviceId) ?: return
        mainHandler.post { cb(result) }
    }

    fun initiateQrPairing(
        context: Context,
        payload: QrPairingPayload,
        onResult: (Result<Unit>) -> Unit
    ) {
        cancelQrPairing(payload.id)
        pendingPins[payload.id] = payload.cert
        pendingPayloads[payload.id] = payload
        callbacks[payload.id] = onResult

        val timeoutRunnable = Runnable {
            if (pendingPins.remove(payload.id) != null) {
                notifyResult(
                    payload.id,
                    Result.failure(IOException("Timed out connecting to ${payload.name}. Ensure both devices are on the same network or paired via Bluetooth."))
                )
            }
        }
        timeoutRunnables[payload.id] = timeoutRunnable
        mainHandler.postDelayed(timeoutRunnable, PAIRING_TIMEOUT_MS)

        scope.launch {
            var service = BackgroundService.instance
            if (service == null) {
                BackgroundService.Start(context)
                for (i in 0 until 20) {
                    Thread.sleep(100)
                    service = BackgroundService.instance
                    if (service != null) break
                }
            }
            val lanProvider = service?.getLanLinkProvider()
            val btProvider = service?.getBluetoothLinkProvider()

            // 1. Primary: Bluetooth RFCOMM if BT MAC is present
            if (!payload.bt.isNullOrEmpty() && btProvider != null) {
                Log.i(TAG, "Attempting primary Bluetooth QR pairing to ${payload.bt}")
                btProvider.onStart()
                val btOk = btProvider.connectToMac(payload.bt)
                if (btOk) {
                    return@launch
                }
            }

            // 2. Fallback: Direct Wi-Fi / WireGuard TCP connection with 4s timeout
            val wifiConnected = payload.ip.isNotEmpty() &&
                lanProvider?.connectDirect(payload.ip, payload.port, payload.id, 4000) == true
            if (wifiConnected) {
                return@launch
            }

            pendingPins.remove(payload.id)
            notifyResult(
                payload.id,
                Result.failure(IOException("Unable to reach ${payload.name} at ${payload.ip}:${payload.port}. Ensure both devices share Wi-Fi and PC firewall allows TCP/UDP 1714–1764."))
            )
        }
    }
}
