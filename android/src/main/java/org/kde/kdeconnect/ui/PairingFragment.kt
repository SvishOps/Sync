/*
 * SPDX-FileCopyrightText: 2014 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.ui

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import com.google.android.material.snackbar.Snackbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.MenuProvider
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.preference.PreferenceManager
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.Device
import org.kde.kdeconnect.KdeConnect
import org.kde.kdeconnect.base.BaseFragment
import org.kde.kdeconnect.helpers.TrustedNetworkHelper
import org.kde.kdeconnect.plugins.clipboard.ClipboardPlugin
import org.kde.kdeconnect.plugins.ping.PingPlugin
import org.kde.kdeconnect.plugins.screenmirror.ScreenMirrorActivity
import org.kde.kdeconnect.plugins.screenmirror.ScreenMirrorService
import org.kde.kdeconnect.plugins.share.SharePlugin
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.screen.pairing.PairingScreen
import org.kde.kdeconnect.ui.compose.screen.pairing.PairingViewModel
import org.kde.kdeconnect_tp.R
import org.kde.kdeconnect_tp.databinding.DevicesListBinding

/**
 * The view that the user will see when there are no devices paired, or when you choose "add a new device" from the sidebar.
 */
class PairingFragment : BaseFragment<DevicesListBinding>() {

    private val viewModel by viewModels<PairingViewModel>()

    private var listRefreshCalledThisFrame = false

    // Single instance so we don't create one observer per updateDeviceList call
    private val connectivityObserver = Observer<Boolean> { updateConnectivityInfoHeader(it) }

    private val qrScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val deviceId = result.data?.getStringExtra(QrScannerActivity.EXTRA_DEVICE_ID)
            if (!deviceId.isNullOrEmpty()) {
                viewModel.onRefresh()
                val device = viewModel.getDeviceById(deviceId) ?: KdeConnect.getInstance().getDevice(deviceId)
                if (device != null) {
                    deviceClicked(device)
                } else {
                    view?.let { Snackbar.make(it, "Paired successfully via QR", Snackbar.LENGTH_SHORT).show() }
                }
            }
        } else {
            val err = result.data?.getStringExtra(QrScannerActivity.EXTRA_ERROR)
            if (!err.isNullOrEmpty()) {
                view?.let { Snackbar.make(it, err, Snackbar.LENGTH_LONG).show() }
            }
        }
    }

    private val menuProvider = object : MenuProvider {

        override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
            menuInflater.inflate(R.menu.pairing, menu)
        }

        override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
            return when (menuItem.itemId) {
                R.id.menu_refresh -> {
                    viewModel.onRefresh()
                    true
                }

                R.id.menu_custom_device_list -> {
                    startActivity(Intent(activity, CustomDevicesActivity::class.java))
                    true
                }

                R.id.menu_trusted_networks -> {
                    startActivity(Intent(activity, TrustedNetworksActivity::class.java))
                    true
                }

                else -> false
            }
        }
    }

    override fun onInflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): DevicesListBinding = DevicesListBinding.inflate(inflater, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setActionBarText(getString(R.string.pairing_title))

        activity?.addMenuProvider(menuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED)

        createComposeView()
    }

    fun hasRequestedPermission(permission: String): Boolean {
        return context
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getBoolean(permission, false)
            ?: false
    }

    fun markPermissionRequested(permission: String) {
        context
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit {
                putBoolean(permission, true)
            }
    }

    private fun createComposeView() {
        binding.composeView.apply {
            setContent {
                KdeTheme(context) {
                    val state by viewModel.pairingUiState.collectAsStateWithLifecycle()

                    PairingScreen(
                        uiState = state,
                        onClick = { deviceId ->
                            viewModel.getDeviceById(deviceId)?.let { device ->
                                deviceClicked(device)
                            }
                        },
                        onQuickAction = { deviceId, action ->
                            val device = viewModel.getDeviceById(deviceId) ?: KdeConnect.getInstance().getDevice(deviceId)
                            if (device != null) {
                                when (action) {
                                    "files" -> {
                                        val btn = device.getPlugin(SharePlugin::class.java)?.getUiButtons()?.firstOrNull()
                                        if (btn != null) btn.onClick(requireActivity()) else deviceClicked(device)
                                    }
                                    "clipboard" -> {
                                        val btn = device.getPlugin(ClipboardPlugin::class.java)?.getUiButtons()?.firstOrNull()
                                        if (btn != null) btn.onClick(requireActivity()) else deviceClicked(device)
                                    }
                                    "mirror" -> {
                                        val intent = Intent(requireContext(), ScreenMirrorActivity::class.java).apply {
                                            putExtra(ScreenMirrorService.EXTRA_DEVICE_ID, device.deviceId)
                                        }
                                        startActivity(intent)
                                    }
                                    "ping" -> {
                                        val entry = device.getPlugin(PingPlugin::class.java)?.getUiMenuEntries()?.firstOrNull()
                                        if (entry != null) {
                                            entry.onClick(requireActivity())
                                            view?.let { Snackbar.make(it, "Ping sent to ${device.name}", Snackbar.LENGTH_SHORT).show() }
                                        } else {
                                            deviceClicked(device)
                                        }
                                    }
                                }
                            }
                        },
                        onWifiSettingsClick = {
                            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                        },
                        onNotificationSettingsClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasRequestedBefore = hasRequestedPermission(Manifest.permission.POST_NOTIFICATIONS)
                                val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(requireActivity(), Manifest.permission.POST_NOTIFICATIONS)
                                if (hasRequestedBefore && !shouldShowRationale) {
                                    openAppDetailsSettings()
                                } else {
                                    markPermissionRequested(Manifest.permission.POST_NOTIFICATIONS)
                                    notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                openAppDetailsSettings()
                            }
                        },
                        onLocalNetworkPermissionClick = @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN) {
                            val hasRequestedBefore = hasRequestedPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)
                            val shouldShowRationale = ActivityCompat.shouldShowRequestPermissionRationale(requireActivity(), Manifest.permission.ACCESS_LOCAL_NETWORK)
                            if (hasRequestedBefore && !shouldShowRationale) {
                                openAppDetailsSettings()
                            } else {
                                markPermissionRequested(Manifest.permission.ACCESS_LOCAL_NETWORK)
                                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                            }
                        },
                        onScanQrClick = {
                            qrScannerLauncher.launch(Intent(requireContext(), QrScannerActivity::class.java))
                        },
                        onBluetoothSettingsClick = {
                            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        onBatterySettingsClick = {
                            requestIgnoreBatteryOptimizations()
                        },
                        onProtocolModeChange = { mode ->
                            val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
                            val enableLan = mode != "bt"
                            val enableBt = mode != "lan"
                            prefs.edit {
                                putBoolean(SettingsFragment.KEY_LAN_ENABLED, enableLan)
                                putBoolean(SettingsFragment.KEY_BLUETOOTH_ENABLED, enableBt)
                            }
                            viewModel.updateProtocolMode(mode)
                            BackgroundService.ForceRefreshConnections(requireContext())
                            val label = when (mode) {
                                "bt" -> "Bluetooth Only"
                                "lan" -> "LAN / Wi-Fi Only"
                                else -> "Auto (LAN > BT)"
                            }
                            view?.let { Snackbar.make(it, "Protocol: $label", Snackbar.LENGTH_SHORT).show() }
                        },
                        onRefresh = { viewModel.onRefresh() },
                        onSettingsClick = {
                            val targetDeviceId = state.connected.firstOrNull()?.id
                                ?: state.remembered.firstOrNull()?.id
                            if (targetDeviceId != null) {
                                startActivity(
                                    Intent(requireContext(), PluginSettingsActivity::class.java).apply {
                                        putExtra(PluginSettingsActivity.EXTRA_DEVICE_ID, targetDeviceId)
                                    }
                                )
                            } else {
                                (activity as? MainActivity)?.openSettings()
                            }
                        }
                    )
                }
            }
        }
    }


    private val notificationsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                updatePermissionsHeader()
                KdeConnect.getInstance().reloadAllDevicePlugins()
            }
        }

    private val localNetworkPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                updatePermissionsHeader()
                BackgroundService.ForceRefreshConnections(requireContext())
            }
        }

    private val appSettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            updatePermissionsHeader()
        }

    private fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", requireContext().packageName, null)
        )
        appSettingsLauncher.launch(intent)
    }

    private fun updateDeviceList() {
        if (!isAdded) {
            //Fragment is not attached to an activity. We will crash if we try to do anything here.
            return
        }

        if (listRefreshCalledThisFrame) {
            // This makes sure we don't try to call list.getFirstVisiblePosition()
            // twice per frame, because the second time the list hasn't been drawn
            // yet and it would always return 0.
            return
        }
        listRefreshCalledThisFrame = true

        //Check if we're on Wi-Fi/Local network. If we still see a device, don't do anything special
        val service = BackgroundService.instance
        if (service == null) {
            updateConnectivityInfoHeader(isConnectedToNonCellularNetwork = true)
        } else {
            // Observed here rather than in onViewCreated() because the service may not exist yet at that point
            service.isConnectedToNonCellularNetwork.observe(viewLifecycleOwner, connectivityObserver)
        }

        updatePermissionsHeader()

        try {
            val allDevices = KdeConnect.getInstance().devices.values.filter {
                it.isReachable || it.isPaired
            }

            viewModel.updateDevices(devices = allDevices)
        } catch (_: IllegalStateException) {
            // Ignore: The activity was closed while we were trying to update it
        } finally {
            listRefreshCalledThisFrame = false
        }
    }

    private fun updateConnectivityInfoHeader(isConnectedToNonCellularNetwork: Boolean) {
        viewModel.updateConnectivity(
            isWifiAvailable = isConnectedToNonCellularNetwork,
            isTrustedNetwork = TrustedNetworkHelper.isTrustedNetwork(requireContext())
        )
    }

    fun updatePermissionsHeader() {
        val hasNotificationsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) == PERMISSION_GRANTED

        val hasLocalNetworkPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_LOCAL_NETWORK) == PERMISSION_GRANTED

        viewModel.updatePermissions(
            hasNotificationsPermission = hasNotificationsPermission,
            hasLocalNetworkPermission = hasLocalNetworkPermission,
        )

        val btManager = requireContext().getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val isBluetoothEnabled = btManager?.adapter?.isEnabled ?: false
        val powerManager = requireContext().getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(requireContext().packageName) ?: true
        viewModel.updateSystemReadiness(
            isBluetoothEnabled = isBluetoothEnabled,
            isIgnoringBatteryOptimizations = isIgnoringBattery
        )

        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        val lanEnabled = prefs.getBoolean(SettingsFragment.KEY_LAN_ENABLED, true)
        val btEnabled = prefs.getBoolean(SettingsFragment.KEY_BLUETOOTH_ENABLED, false)
        val mode = when {
            lanEnabled && btEnabled -> "auto"
            btEnabled -> "bt"
            else -> "lan"
        }
        viewModel.updateProtocolMode(mode)
    }

    private fun requestIgnoreBatteryOptimizations() {
        val ctx = requireContext()
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${ctx.packageName}")
            }
            appSettingsLauncher.launch(intent)
        } catch (_: Exception) {
            appSettingsLauncher.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    override fun onStart() {
        super.onStart()
        KdeConnect.getInstance().addDeviceListChangedCallback("PairingFragment") {
            activity?.runOnUiThread { this.updateDeviceList() }
        }
        BackgroundService.ForceRefreshConnections(requireContext()) // force a network re-discover
        updateDeviceList()
    }

    override fun onStop() {
        KdeConnect.getInstance().removeDeviceListChangedCallback("PairingFragment")
        super.onStop()
    }

    fun deviceClicked(device: Device) {
        (activity as? MainActivity)?.onDeviceSelected(
            device.deviceId,
            !device.isPaired || !device.isReachable
        )
    }

    companion object {
        private const val PREFS_NAME = "permission_prefs"
    }
}
