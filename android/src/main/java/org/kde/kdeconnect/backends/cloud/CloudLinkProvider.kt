/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.backends.cloud

import android.content.Context
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import androidx.preference.PreferenceManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.kde.kdeconnect.DeviceInfo
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.backends.BaseLinkProvider
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.helpers.security.SslHelper
import org.kde.kdeconnect.ui.SettingsFragment
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class CloudLinkProvider(private val context: Context) : BaseLinkProvider() {

    override val name: String = "CloudLinkProvider"
    override val priority: Int = 10 // Auto-fallback when LAN/Bluetooth are unavailable (not close)

    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val links = ConcurrentHashMap<String, CloudLink>()
    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var isStarted = false
    @Volatile private var activeUrl: String = ""

    private val reconnectRunnable = Runnable {
        if (isStarted) connect()
    }

    private fun isEnabled(): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(SettingsFragment.KEY_CLOUD_ENABLED, false)

    override fun onStart() {
        isStarted = true
        if (isEnabled()) {
            connect()
        }
    }

    override fun onStop() {
        isStarted = false
        mainHandler.removeCallbacks(reconnectRunnable)
        teardownSocket()
        clearLinks()
    }

    override fun onNetworkChange(network: Network?) {
        if (!isStarted) return
        mainHandler.removeCallbacks(reconnectRunnable)
        teardownSocket()
        clearLinks()
        if (isEnabled()) {
            connect()
        }
    }

    private fun clearLinks() {
        val snapshot = links.values.toList()
        links.clear()
        for (link in snapshot) {
            onConnectionLost(link)
        }
    }

    private fun teardownSocket() {
        webSocket?.close(1000, "Stopping")
        webSocket = null
    }

    private fun connect() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val serverUrl = prefs.getString(SettingsFragment.KEY_CLOUD_SERVER_URL, "")?.trim().orEmpty()
        val roomToken = prefs.getString(SettingsFragment.KEY_CLOUD_ROOM_TOKEN, "")?.trim().orEmpty()
        if (serverUrl.isEmpty() || roomToken.isEmpty()) return

        activeUrl = serverUrl
        val request = try {
            Request.Builder().url(serverUrl).build()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid Cloud Server URL: $serverUrl", e)
            return
        }

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "Connected to Sync Cloud: $serverUrl")
                sendHello(webSocket, roomToken)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "Sync Cloud connection failed: ${t.message}")
                handleDisconnect()
            }
        })
    }

    private fun handleDisconnect() {
        webSocket = null
        clearLinks()
        if (isStarted && isEnabled()) {
            mainHandler.removeCallbacks(reconnectRunnable)
            mainHandler.postDelayed(reconnectRunnable, 5000L)
        }
    }

    private fun sendHello(ws: WebSocket, roomToken: String) {
        val myInfo = DeviceHelper.getDeviceInfo(context)
        val identity = myInfo.toIdentityPacket()
        val certB64 = Base64.encodeToString(SslHelper.certificate.encoded, Base64.NO_WRAP)
        identity["certificate"] = "-----BEGIN CERTIFICATE-----\n$certB64\n-----END CERTIFICATE-----\n"

        val hello = JSONObject().apply {
            put("type", "hello")
            put("roomToken", roomToken)
            put("deviceId", myInfo.id)
            put("identity", JSONObject(identity.serialize()))
        }
        ws.send(hello.toString())
    }

    private fun handleServerMessage(text: String) {
        try {
            val obj = JSONObject(text)
            when (obj.optString("type")) {
                "peer_online" -> {
                    val peerId = obj.optString("deviceId")
                    val identityObj = obj.optJSONObject("identity") ?: return
                    if (peerId.isEmpty() || peerId == DeviceHelper.getDeviceId(context)) return

                    val pem = identityObj.optString("certificate", "")
                    if (pem.isEmpty()) return
                    val cert = CertificateFactory.getInstance("X.509")
                        .generateCertificate(ByteArrayInputStream(pem.toByteArray(Charsets.UTF_8)))
                    val np = NetworkPacket.unserialize(identityObj.toString())
                    val info = DeviceInfo.fromIdentityPacketAndCert(np, cert)

                    links.remove(peerId)?.let { onConnectionLost(it) }
                    val link = CloudLink(context, info, this, activeUrl)
                    links[peerId] = link
                    onConnectionReceived(link)
                }
                "peer_offline" -> {
                    val peerId = obj.optString("deviceId")
                    links.remove(peerId)?.let { onConnectionLost(it) }
                }
                "packet" -> {
                    val fromId = obj.optString("from")
                    val link = links[fromId] ?: return
                    val payloadObj = obj.optJSONObject("payload") ?: return
                    val np = NetworkPacket.unserialize(payloadObj.toString())
                    link.deliverPacket(np)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to handle Sync Cloud message: ${e.message}")
        }
    }

    fun sendPacketToDevice(deviceId: String, np: NetworkPacket): Boolean {
        val ws = webSocket ?: return false
        return try {
            val frame = JSONObject().apply {
                put("type", "packet")
                put("to", deviceId)
                put("payload", JSONObject(np.serialize()))
            }
            ws.send(frame.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send packet over Sync Cloud: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "CloudLinkProvider"
    }
}
