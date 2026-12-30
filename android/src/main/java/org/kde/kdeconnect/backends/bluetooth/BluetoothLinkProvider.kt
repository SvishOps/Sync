/*
 * SPDX-FileCopyrightText: 2016 Saikrishna Arcot <saiarcot895@gmail.com>
 * SPDX-FileCopyrightText: 2024 Rob Emery <git@mintsoft.net>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.backends.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Network
import android.os.Build
import android.os.Parcelable
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.kde.kdeconnect.Device
import org.kde.kdeconnect.DeviceInfo
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.backends.BaseLinkProvider
import org.kde.kdeconnect.extensions.closeSafe
import org.kde.kdeconnect.extensions.getParcelableArrayExtraCompat
import org.kde.kdeconnect.extensions.getParcelableExtraCompat
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.helpers.QrPairingManager
import org.kde.kdeconnect.helpers.ThreadHelper
import org.kde.kdeconnect.helpers.TrustedDevices
import org.kde.kdeconnect.helpers.security.SslHelper
import org.kde.kdeconnect.ui.SettingsFragment
import java.io.Closeable
import java.io.IOException
import java.io.InputStreamReader
import java.io.Reader
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.text.Charsets.UTF_8

class BluetoothLinkProvider(private val context: Context) : BaseLinkProvider() {
    private val visibleDevices: MutableMap<String, BluetoothLink> = HashMap()
    private val sockets: MutableMap<BluetoothDevice?, BluetoothSocket> = HashMap()
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var serverRunnable: ServerRunnable? = null
    private var clientRunnable: ClientRunnable? = null
    private val clientRunning = AtomicBoolean(false)
    private val reconnectScope = CoroutineScope(Dispatchers.IO)
    private var reconnectJob: Job? = null
    private val lastConnectAttemptByMac = ConcurrentHashMap<String, Long>()
    @Volatile
    private var isStarted = false

    @Throws(CertificateException::class)
    private fun addLink(identityPacket: NetworkPacket, link: BluetoothLink) {
        val deviceId = identityPacket.getString("deviceId")
        Log.i("BluetoothLinkProvider", "addLink to $deviceId")
        val oldLink = visibleDevices[deviceId]
        if (oldLink == link) {
            Log.e("BluetoothLinkProvider", "oldLink == link. This should not happen!")
            return
        }
        synchronized(visibleDevices) { visibleDevices.put(deviceId, link) }
        if (TrustedDevices.isTrustedDevice(context, deviceId)) {
            link.bluetoothAddress?.let { mac ->
                TrustedDevices.saveLastBluetoothAddress(context, deviceId, mac)
            }
        }
        onConnectionReceived(link)
        link.startListening()
        link.packetReceived(identityPacket)
        QrPairingManager.onLinkEstablished(context, deviceId)
        if (oldLink != null) {
            Log.i("BluetoothLinkProvider", "Removing old connection to same device")
            oldLink.disconnect()
        }
        if (!hasOfflineTrustedDevices()) {
            reconnectJob?.cancel()
            reconnectJob = null
        }
    }

    init {
        if (bluetoothAdapter == null) {
            Log.e("BluetoothLinkProvider", "No bluetooth adapter found.")
        }
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasBluetoothScanPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
    }

    private fun isBluetoothReady(): Boolean {
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        if (!preferences.getBoolean(SettingsFragment.KEY_BLUETOOTH_ENABLED, false)) {
            return false
        }
        if (!hasBluetoothConnectPermission()) {
            Log.w("BluetoothLinkProvider", "Missing BLUETOOTH_CONNECT permission; skipping BluetoothLinkProvider startup")
            return false
        }
        return try {
            bluetoothAdapter != null && bluetoothAdapter.isEnabled
        } catch (e: SecurityException) {
            Log.w("BluetoothLinkProvider", "SecurityException checking bluetoothAdapter.isEnabled", e)
            false
        }
    }

    private fun hasOfflineTrustedDevices(): Boolean {
        return TrustedDevices.getAllTrustedDevices(context).any { id ->
            KdeConnect.getInstance().getDevice(id)?.isReachable != true
        }
    }

    @Synchronized
    override fun onStart() {
        isStarted = true
        if (!isBluetoothReady()) {
            return
        }
        Log.i("BluetoothLinkProvider", "onStart called")

        if (serverRunnable == null) {
            serverRunnable = ServerRunnable()
            ThreadHelper.runOnNewThread(serverRunnable!!)
        }

        triggerReconnect(forceResetCooldown = false)
    }

    @Synchronized
    override fun onNetworkChange(network: Network?) {
        Log.i("BluetoothLinkProvider", "onNetworkChange called")
        if (!isBluetoothReady()) {
            stopTransportOnly()
            return
        }
        if (!isStarted || serverRunnable == null) {
            onStart()
            return
        }
        triggerReconnect(forceResetCooldown = false)
    }

    @Synchronized
    fun onBluetoothStateChanged(enabled: Boolean) {
        Log.i("BluetoothLinkProvider", "onBluetoothStateChanged: $enabled")
        if (!enabled) {
            lastConnectAttemptByMac.clear()
            stopTransportOnly()
            return
        }
        lastConnectAttemptByMac.clear()
        if (!isBluetoothReady()) {
            return
        }
        isStarted = true
        if (serverRunnable == null) {
            serverRunnable = ServerRunnable()
            ThreadHelper.runOnNewThread(serverRunnable!!)
        }
        triggerReconnect(forceResetCooldown = true)
    }

    @Synchronized
    fun onAclConnected(device: BluetoothDevice) {
        if (!isBluetoothReady()) {
            return
        }
        val mac = device.address ?: return
        val isRememberedTrusted = TrustedDevices.getAllTrustedDevices(context).any { id ->
            val savedMac = TrustedDevices.getLastBluetoothAddress(context, id)
            savedMac != null && savedMac.equals(mac, ignoreCase = true)
        }
        if (!isRememberedTrusted) {
            return
        }
        Log.i("BluetoothLinkProvider", "ACL connected to remembered trusted device $mac, triggering reconnect")
        lastConnectAttemptByMac.remove(mac.lowercase())
        if (serverRunnable == null) {
            serverRunnable = ServerRunnable()
            ThreadHelper.runOnNewThread(serverRunnable!!)
        }
        attemptConnectToMacWithCooldown(mac, force = true)
    }

    @Synchronized
    private fun stopTransportOnly() {
        reconnectJob?.cancel()
        reconnectJob = null
        clientRunnable?.stopProcessing()
        serverRunnable?.stopProcessing()
        clientRunnable = null
        serverRunnable = null
        clientRunning.set(false)
    }

    @Synchronized
    override fun onStop() {
        isStarted = false
        if (clientRunnable == null && serverRunnable == null && reconnectJob == null) {
            return
        }
        Log.i("BluetoothLinkProvider", "onStop called")
        stopTransportOnly()
    }

    private fun attemptConnectToMacWithCooldown(macAddress: String, force: Boolean = false) {
        val key = macAddress.lowercase()
        val now = SystemClock.elapsedRealtime()
        val last = lastConnectAttemptByMac[key]
        if (!force && last != null && now - last < CONNECT_COOLDOWN_MS) {
            return
        }
        lastConnectAttemptByMac[key] = now
        connectToMac(macAddress)
    }

    private fun reconnectRememberedDevices(force: Boolean) {
        if (!isBluetoothReady()) {
            return
        }
        for (deviceId in TrustedDevices.getAllTrustedDevices(context)) {
            if (synchronized(visibleDevices) { visibleDevices.containsKey(deviceId) }) continue
            if (KdeConnect.getInstance().getDevice(deviceId)?.isReachable == true) continue
            val savedMac = TrustedDevices.getLastBluetoothAddress(context, deviceId) ?: continue
            attemptConnectToMacWithCooldown(savedMac, force = force)
        }
    }

    private fun startClientDiscoveryIfIdle() {
        if (!isBluetoothReady()) {
            return
        }
        if (!clientRunning.compareAndSet(false, true)) {
            return
        }
        val runnable = ClientRunnable()
        clientRunnable = runnable
        ThreadHelper.runOnNewThread(runnable)
    }

    @Synchronized
    private fun triggerReconnect(forceResetCooldown: Boolean) {
        if (!isBluetoothReady()) {
            return
        }
        if (forceResetCooldown) {
            lastConnectAttemptByMac.clear()
        }
        reconnectRememberedDevices(force = forceResetCooldown)
        startClientDiscoveryIfIdle()
        scheduleReconnectLoop(resetBackoff = forceResetCooldown)
    }

    @Synchronized
    private fun scheduleReconnectLoop(resetBackoff: Boolean) {
        if (!isStarted || !isBluetoothReady() || !hasOfflineTrustedDevices()) {
            reconnectJob?.cancel()
            reconnectJob = null
            return
        }
        if (reconnectJob?.isActive == true && !resetBackoff) {
            return
        }
        reconnectJob?.cancel()
        reconnectJob = reconnectScope.launch {
            var delayIndex = 0
            while (isActive && isStarted && isBluetoothReady() && hasOfflineTrustedDevices()) {
                val delayMs = RECONNECT_BACKOFF_MS[delayIndex.coerceAtMost(RECONNECT_BACKOFF_MS.lastIndex)]
                delay(delayMs)
                if (!isStarted || !isBluetoothReady() || !hasOfflineTrustedDevices()) break
                reconnectRememberedDevices(force = false)
                if (delayIndex < RECONNECT_BACKOFF_MS.lastIndex) {
                    delayIndex++
                }
            }
        }
    }

    override val name: String = "BluetoothLinkProvider"

    override val priority: Int = 20 // LAN (30) > Bluetooth (20) > OCI Cloud (10)

    fun disconnectedLink(link: BluetoothLink, remoteAddress: BluetoothDevice?) {
        Log.i("BluetoothLinkProvider", "disconnectedLink called")
        synchronized(sockets) { sockets.remove(remoteAddress) }
        synchronized(visibleDevices) { visibleDevices.remove(link.deviceId) }
        onConnectionLost(link)
        if (isStarted && isBluetoothReady() && TrustedDevices.isTrustedDevice(context, link.deviceId)) {
            scheduleReconnectLoop(resetBackoff = true)
        }
    }

    fun connectToMac(macAddress: String): Boolean {
        if (!hasBluetoothConnectPermission()) {
            Log.w("BluetoothLinkProvider", "Missing BLUETOOTH_CONNECT permission for connectToMac")
            return false
        }
        val adapter = bluetoothAdapter ?: return false
        return try {
            if (!adapter.isEnabled) return false
            val device = adapter.getRemoteDevice(macAddress)
            ThreadHelper.runOnNewThread(ClientConnect(device))
            true
        } catch (e: SecurityException) {
            Log.w("BluetoothLinkProvider", "SecurityException connecting to BT MAC $macAddress: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w("BluetoothLinkProvider", "Failed to connect to BT MAC $macAddress: ${e.message}")
            false
        }
    }

    private fun isCertificateValid(deviceInfo: DeviceInfo): Boolean {
        if (!QrPairingManager.verifyPeerCertificate(deviceInfo.id, deviceInfo.certificate)) {
            return false
        }
        val certDeviceId = SslHelper.getCommonNameFromCertificate(deviceInfo.certificate as X509Certificate)
        if (certDeviceId != deviceInfo.id) {
            Log.w("BluetoothLinkProvider", "DeviceID in cert doesn't match deviceID in identity packet: ${deviceInfo.id} vs $certDeviceId")
            return false
        }
        if (TrustedDevices.isTrustedDevice(context, deviceInfo.id)
            && deviceInfo.certificate != TrustedDevices.getDeviceCertificate(context, deviceInfo.id)) {
            Log.w("BluetoothLinkProvider", "Certificate doesn't match the one stored for trusted device ${deviceInfo.id}")
            return false
        }
        return true
    }

    private fun rejectConnection(device: BluetoothDevice?, socket: BluetoothSocket, connection: Closeable) {
        connection.closeSafe()
        // Only remove the entry if it's still ours, so we don't drop the socket of an existing link
        synchronized(sockets) { sockets.remove(device, socket) }
    }

    private inner class ServerRunnable : Runnable {
        private var continueProcessing = true
        private var serverSocket: BluetoothServerSocket? = null
        fun stopProcessing() {
            continueProcessing = false
            serverSocket?.closeSafe()
        }

        override fun run() {
            serverSocket = try {
                bluetoothAdapter!!.listenUsingRfcommWithServiceRecord("KDE Connect", SERVICE_UUID)
            } catch (e: IOException) {
                Log.e("KDEConnect", "Exception", e)
                return
            } catch (e: SecurityException) {
                Log.e("KDEConnect", "Security Exception for CONNECT", e)

                PreferenceManager.getDefaultSharedPreferences(context).edit {
                    putBoolean(SettingsFragment.KEY_BLUETOOTH_ENABLED, false)
                }

                return
            }
            try {
                while (continueProcessing) {
                    val socket = serverSocket!!.accept()
                    connect(socket)
                }
            } catch (e: Exception) {
                Log.d("BTLinkProvider/Server", "Bluetooth Server error", e)
            } finally {
                serverSocket?.closeSafe()
                synchronized(this@BluetoothLinkProvider) {
                    if (serverRunnable === this) {
                        serverRunnable = null
                    }
                }
            }
        }

        @Throws(Exception::class)
        private fun connect(socket: BluetoothSocket) {
            synchronized(sockets) {
                if (sockets.containsKey(socket.remoteDevice)) {
                    Log.i("BTLinkProvider/Server", "Received duplicate connection from ${socket.remoteDevice.address}")
                    socket.closeSafe()
                    return
                } else {
                    sockets.put(socket.remoteDevice, socket)
                }
            }
            Log.i("BTLinkProvider/Server", "Received connection from ${socket.remoteDevice.address}")

            //Delay to let bluetooth initialize stuff correctly
            try {
                Thread.sleep(500)
            } catch (e: Exception) {
                rejectConnection(socket.remoteDevice, socket, socket)
                throw e
            }
            var connection: ConnectionMultiplexer? = null
            try {
                connection = ConnectionMultiplexer(socket)
                val outputStream = connection.defaultOutputStream
                val inputStream = connection.defaultInputStream

                val myDeviceInfo = DeviceHelper.getDeviceInfo(context)
                val np = myDeviceInfo.toIdentityPacket()
                val myCertificate = Base64.encodeToString(SslHelper.certificate.encoded, 0)
                val pemEncodedCertificate = "-----BEGIN CERTIFICATE-----\n$myCertificate\n-----END CERTIFICATE-----\n"

                np["certificate"] = pemEncodedCertificate

                val message = np.serialize().toByteArray(UTF_8)
                outputStream.write(message)
                outputStream.flush()
                Log.i("BTLinkProvider/Server", "Sent identity packet")

                // Listen for the response
                val sb = StringBuilder()
                val reader: Reader = InputStreamReader(inputStream, UTF_8)
                var charsRead = 0
                val buf = CharArray(512)
                while (sb.lastIndexOf("\n") == -1 && reader.read(buf).also { charsRead = it } != -1) {
                    sb.append(buf, 0, charsRead)
                }
                val response = sb.toString().substringBefore('\n') // the last chunk may contain the start of the next packet
                val identityPacket = NetworkPacket.unserialize(response)
                if (!DeviceInfo.isValidIdentityPacket(identityPacket)) {
                    Log.w("BTLinkProvider/Server", "Invalid identity packet received.")
                    rejectConnection(socket.remoteDevice, socket, connection)
                    return
                }
                Log.i("BTLinkProvider/Server", "Received identity packet")
                val pemEncodedCertificateString = identityPacket.getString("certificate")
                val base64CertificateString = pemEncodedCertificateString
                        .replace("-----BEGIN CERTIFICATE-----\n", "")
                        .replace("-----END CERTIFICATE-----\n", "")
                val pemEncodedCertificateBytes = Base64.decode(base64CertificateString, 0)
                val certificate = SslHelper.parseCertificate(pemEncodedCertificateBytes)
                val deviceInfo = DeviceInfo.fromIdentityPacketAndCert(identityPacket, certificate)
                if (!isCertificateValid(deviceInfo)) {
                    rejectConnection(socket.remoteDevice, socket, connection)
                    return
                }
                Log.i("BTLinkProvider/Server", "About to create link")
                val link = BluetoothLink(context, connection,
                        inputStream, outputStream, socket.remoteDevice,
                        deviceInfo, this@BluetoothLinkProvider)
                Log.i("BTLinkProvider/Server", "About to addLink")
                addLink(identityPacket, link)
                Log.i("BTLinkProvider/Server", "Link Added")
            } catch (e: Exception) {
                Log.i("BTLinkProvider/Server", "Exception thrown, removing socket", e)
                rejectConnection(socket.remoteDevice, socket, connection ?: socket)
                throw e
            }
        }
    }

    object ClientRunnableSingleton {
        val connectionThreads: MutableMap<BluetoothDevice?, Thread> = HashMap()
    }

    private inner class ClientRunnable : BroadcastReceiver(), Runnable {
        private var continueProcessing = true
        fun stopProcessing() {
            continueProcessing = false
        }

        override fun run() {
            var receiverRegistered = false
            try {
                Log.i("ClientRunnable", "run called")
                val filter = IntentFilter(BluetoothDevice.ACTION_UUID)
                ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_EXPORTED)
                receiverRegistered = true
                Log.i("ClientRunnable", "receiver registered")
                if (continueProcessing) {
                    Log.i("ClientRunnable", "before connectToDevices")
                    discoverDeviceServices()
                    Log.i("ClientRunnable", "after connectToDevices")
                    try {
                        Thread.sleep(15000)
                    } catch (_: InterruptedException) {
                    }
                }
            } catch (se: SecurityException) {
                Log.w("BluetoothLinkProvider", se)
            } catch (ia: IllegalArgumentException) {
                Log.w("BluetoothLinkProvider", ia) // Happens sometimes in unregisterReceiver
            } finally {
                if (receiverRegistered) {
                    try {
                        Log.i("ClientRunnable", "unregisteringReceiver")
                        context.unregisterReceiver(this)
                    } catch (_: IllegalArgumentException) {
                    }
                }
                clientRunning.set(false)
                synchronized(this@BluetoothLinkProvider) {
                    if (clientRunnable === this) {
                        clientRunnable = null
                    }
                }
            }
        }

        /**
         * Tell Android to use ServiceDiscoveryProtocol to update the
         * list of available UUIDs associated with Bluetooth devices
         * that are bluetooth-paired-but-not-yet-kde-paired
         */
        private fun discoverDeviceServices() {
            if (!hasBluetoothConnectPermission()) {
                Log.w("ClientRunnable", "Missing BLUETOOTH_CONNECT permission; skipping discoverDeviceServices")
                return
            }
            Log.i("ClientRunnable", "connectToDevices called")
            val pairedDevices = try {
                bluetoothAdapter!!.bondedDevices
            } catch (e: SecurityException) {
                Log.w("ClientRunnable", "SecurityException reading bondedDevices", e)
                return
            }
            if (pairedDevices == null) {
                Log.i("BluetoothLinkProvider", "Paired Devices is NULL")
                return
            }
            Log.i("BluetoothLinkProvider", "Bluetooth adapter paired devices: ${pairedDevices.size}")

            // Loop through Bluetooth paired devices
            for (device in pairedDevices) {
                // If a socket exists for this, then it has been paired in KDE
                if (sockets.containsKey(device)) {
                    continue
                }
                if (!canRunKdeConnect(device)) {
                    Log.i("ClientRunnable", "Skipping device that can't run KDE Connect: $device")
                    continue
                }
                Log.i("ClientRunnable", "Calling fetchUuidsWithSdp for device: $device")
                device.fetchUuidsWithSdp()
                val deviceUuids = device.uuids
                if (deviceUuids != null) {
                    for (thisUuid in deviceUuids) {
                        Log.i("ClientRunnable", "device $device uuid: $thisUuid")
                    }
                }
            }
        }

        /**
         * SDP has to page the remote device, so every bonded device that is out of range
         * keeps the radio busy until the page timeout (~5 s). Skip devices that can't run
         * KDE Connect: LE-only devices (no RFCOMM) and car kits, headsets, speakers, mice,
         * watches, etc.
         */
        @SuppressLint("MissingPermission")
        private fun canRunKdeConnect(device: BluetoothDevice): Boolean {
            if (device.type == BluetoothDevice.DEVICE_TYPE_LE) {
                return false
            }
            return when (device.bluetoothClass?.majorDeviceClass) {
                BluetoothClass.Device.Major.AUDIO_VIDEO,
                BluetoothClass.Device.Major.PERIPHERAL,
                BluetoothClass.Device.Major.IMAGING,
                BluetoothClass.Device.Major.WEARABLE,
                BluetoothClass.Device.Major.TOY,
                BluetoothClass.Device.Major.HEALTH -> false
                else -> true
            }
        }

        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            if (BluetoothDevice.ACTION_UUID == action) {
                Log.i("BluetoothLinkProvider", "Action matches")
                val device = intent.getParcelableExtraCompat<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                val activeUuids = intent.getParcelableArrayExtraCompat<Parcelable>(BluetoothDevice.EXTRA_UUID)
                if (sockets.containsKey(device)) {
                    Log.i("BluetoothLinkProvider", "sockets contains device")
                    return
                }
                if (activeUuids == null) {
                    Log.i("BluetoothLinkProvider", "activeUuids is null")
                    return
                }
                for (uuid in activeUuids) {
                    if (uuid.toString() == SERVICE_UUID.toString() || uuid.toString() == BYTE_REVERSED_SERVICE_UUID.toString()) {
                        Log.i("BluetoothLinkProvider", """calling connectToDevice for device: ${device?.address}""")
                        connectToDevice(device)
                        return
                    }
                }
            }
        }

        private fun connectToDevice(device: BluetoothDevice?) {
            synchronized(ClientRunnableSingleton.connectionThreads) {
                if (!ClientRunnableSingleton.connectionThreads.containsKey(device) || !ClientRunnableSingleton.connectionThreads[device]!!.isAlive) {
                    val connectionThread = Thread(ClientConnect(device))
                    connectionThread.start()
                    ClientRunnableSingleton.connectionThreads[device] = connectionThread
                }
            }
        }
    }

    private inner class ClientConnect(private val device: BluetoothDevice?) : Runnable {
        override fun run() {
            connectToDevice()
        }

        private fun connectToDevice() {
            if (synchronized(sockets) { sockets.containsKey(device) }) {
                Log.i("BTLinkProvider/Client", "Already connected to ${device?.address}")
                return
            }
            var socket: BluetoothSocket? = null
            try {
                if (!hasBluetoothConnectPermission()) {
                    Log.w("BTLinkProvider/Client", "Missing BLUETOOTH_CONNECT permission; aborting connect")
                    device?.address?.let { QrPairingManager.onBluetoothConnectFailed(it) }
                    return
                }
                if (hasBluetoothScanPermission()) {
                    Log.i("BTLinkProvider/Client", "Cancelling Discovery")
                    bluetoothAdapter!!.cancelDiscovery()
                }
                Log.i("BTLinkProvider/Client", "Creating RFCommSocket to Service Record")
                socket = device!!.createRfcommSocketToServiceRecord(SERVICE_UUID)
                Log.i("BTLinkProvider/Client", "Connecting to ServiceRecord Socket")
                socket.connect()
            } catch (e: IOException) {
                Log.e("BTLinkProvider/Client", "Could not connect to KDE Connect service on ${device?.address}", e)
                socket?.closeSafe()
                device?.address?.let { QrPairingManager.onBluetoothConnectFailed(it) }
                return
            } catch (e: SecurityException) {
                Log.e("BTLinkProvider/Client", "Security Exception connecting to ${device?.address}", e)
                socket?.closeSafe()
                device?.address?.let { QrPairingManager.onBluetoothConnectFailed(it) }
                return
            }
            synchronized(sockets) {
                // The server thread might have accepted a connection from this device while we were connecting
                if (sockets.containsKey(device)) {
                    Log.i("BTLinkProvider/Client", "Already connected to ${device.address}, dropping new connection")
                    socket.closeSafe()
                    return
                }
                sockets.put(device, socket)
            }
            Log.i("BTLinkProvider/Client", "Connected to ${device.address}")
            var connection: ConnectionMultiplexer? = null
            try {
                //Delay to let bluetooth initialize stuff correctly
                Thread.sleep(500)
                connection = ConnectionMultiplexer(socket)
                val outputStream = connection.defaultOutputStream
                val inputStream = connection.defaultInputStream
                Log.i("BTLinkProvider/Client","Device: ${device.address} Before inputStream.read()")
                var character = 0
                val sb = StringBuilder()
                while (sb.lastIndexOf("\n") == -1 && inputStream.read().also { character = it } != -1) {
                    sb.append(character.toChar())
                }
                Log.i("BTLinkProvider/Client", "Device: ${device.address} Before sb.toString()")
                val message = sb.toString()
                Log.i("BTLinkProvider/Client", "Device: ${device.address} Before unserialize (message: '$message')")
                val identityPacket = NetworkPacket.unserialize(message)
                Log.i("BTLinkProvider/Client", "Device: ${device.address} After unserialize")

                if (!DeviceInfo.isValidIdentityPacket(identityPacket)) {
                    Log.w("BTLinkProvider/Client", "Invalid identity packet received.")
                    rejectConnection(device, socket, connection)
                    QrPairingManager.onBluetoothConnectFailed(device.address)
                    return
                }

                Log.i("BTLinkProvider/Client", "Received identity packet")
                val myId = DeviceHelper.getDeviceId(context)
                if (identityPacket.getString("deviceId") == myId) {
                    // Probably won't happen, but just to be safe
                    rejectConnection(device, socket, connection)
                    return
                }
                if (visibleDevices.containsKey(identityPacket.getString("deviceId"))) {
                    rejectConnection(device, socket, connection)
                    return
                }
                Log.i("BTLinkProvider/Client", "identity packet received, creating link")
                val pemEncodedCertificateString = identityPacket.getString("certificate")
                val base64CertificateString = pemEncodedCertificateString
                        .replace("-----BEGIN CERTIFICATE-----\n", "")
                        .replace("-----END CERTIFICATE-----\n", "")

                val pemEncodedCertificateBytes = Base64.decode(base64CertificateString, 0)
                val certificate = SslHelper.parseCertificate(pemEncodedCertificateBytes)
                val deviceInfo = DeviceInfo.fromIdentityPacketAndCert(identityPacket, certificate)
                if (!isCertificateValid(deviceInfo)) {
                    rejectConnection(device, socket, connection)
                    QrPairingManager.onBluetoothConnectFailed(device.address)
                    return
                }
                val link = BluetoothLink(context, connection, inputStream, outputStream,
                        socket.remoteDevice, deviceInfo, this@BluetoothLinkProvider)

                val myDeviceInfo = DeviceHelper.getDeviceInfo(context)
                val np2 = myDeviceInfo.toIdentityPacket()
                val myCertificate = Base64.encodeToString(SslHelper.certificate.encoded, 0)
                val pemEncodedCertificate = "-----BEGIN CERTIFICATE-----\n$myCertificate\n-----END CERTIFICATE-----\n"

                np2["certificate"] = pemEncodedCertificate
                Log.i("BTLinkProvider/Client", "about to send packet np2")
                link.sendPacket(np2, object : Device.SendPacketStatusCallback() {
                    override fun onSuccess() {
                        try {
                            addLink(identityPacket, link)
                        } catch (e: CertificateException) {
                            e.printStackTrace()
                        }
                    }

                    override fun onFailure(e: Throwable) {
                        Log.w("BTLinkProvider/Client", "Failed to send identity packet np2 to ${device.address}: ${e.message}")
                        rejectConnection(device, socket, connection ?: socket)
                        QrPairingManager.onBluetoothConnectFailed(device.address)
                    }
                }, true)
            } catch (e: Exception) {
                Log.e("BTLinkProvider/Client", "Connection lost/disconnected on ${device.address}", e)
                rejectConnection(device, socket, connection ?: socket)
                QrPairingManager.onBluetoothConnectFailed(device.address)
            }
        }
    }

    companion object {
        private val SERVICE_UUID = UUID.fromString("185f3df4-3268-4e3f-9fca-d4d5059915bd")
        private val BYTE_REVERSED_SERVICE_UUID = UUID(java.lang.Long.reverseBytes(SERVICE_UUID.leastSignificantBits), java.lang.Long.reverseBytes(SERVICE_UUID.mostSignificantBits))
        private const val CONNECT_COOLDOWN_MS = 15_000L
        private val RECONNECT_BACKOFF_MS = longArrayOf(5_000L, 15_000L, 30_000L, 60_000L)
    }
}
