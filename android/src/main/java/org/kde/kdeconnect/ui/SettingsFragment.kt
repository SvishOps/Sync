/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputFilter.LengthFilter
import android.text.Spanned
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.extensions.setupBottomPadding
import org.kde.kdeconnect.helpers.CreateFileParams
import org.kde.kdeconnect.helpers.CreateFileResultContract
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.helpers.DeviceHelper.getDeviceName
import org.kde.kdeconnect.helpers.NotificationHelper
import org.kde.kdeconnect.ui.ThemeUtil.applyTheme
import org.kde.kdeconnect_tp.BuildConfig
import org.kde.kdeconnect_tp.R

class SettingsFragment : PreferenceFragmentCompat() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        if (activity != null) {
            (activity as? MainActivity)?.supportActionBar?.setTitle(R.string.settings)
            (activity as? MainActivity)?.supportActionBar?.subtitle = null
        }
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        val screen = preferenceManager.createPreferenceScreen(context)

        listOf(
            deviceNamePref(context),
            themePref(context),
            persistentNotificationPref(context),
            trustedNetworkPref(context),
            devicesByIpPref(context),
            bluetoothSupportPref(context),
            cloudSyncEnabledPref(context),
            cloudServerUrlPref(context),
            cloudRoomTokenPref(context),
            exportLogsPref(context),
            checkUpdatesPref(context),
            moreSettingsPref(context),
        ).forEach(screen::addPreference)

        preferenceScreen = screen
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setupBottomPadding()
    }

    override fun onDestroyView() {
        bluetoothPermissionsDialog?.dismiss()
        bluetoothPermissionsDialog = null
        super.onDestroyView()
    }

    private fun deviceNamePref(context: Context) = EditTextPreference(context).apply {
        key = DeviceHelper.KEY_DEVICE_NAME_PREFERENCE
        isSelectable = true
        setOnBindEditTextListener { editText: EditText ->
            editText.setSingleLine()
            editText.filters = arrayOf(
                InputFilter { source: CharSequence, start: Int, end: Int, _: Spanned?, _: Int, _: Int ->
                    DeviceHelper.filterDeviceNameInput(source, start, end)
                },
                LengthFilter(DeviceHelper.MAX_DEVICE_NAME_LENGTH),
            )
        }
        val deviceName = getDeviceName(context)
        setTitle(R.string.settings_rename)
        summary = deviceName
        setDialogTitle(R.string.device_rename_title)
        text = deviceName
        setPositiveButtonText(R.string.device_rename_confirm)
        setNegativeButtonText(R.string.cancel)
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any? ->
            val name = new as String?
            if (name.isNullOrBlank()) {
                if (view != null) {
                    val snackbar = Snackbar.make(requireView(), R.string.invalid_device_name, Snackbar.LENGTH_LONG)
                    val currentTheme = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    if (currentTheme != Configuration.UI_MODE_NIGHT_YES) {
                        // white color is set to the background of snackbar if dark mode is off
                        snackbar.view.setBackgroundColor(Color.WHITE)
                    }
                    snackbar.show()
                }
                false
            }
            else {
                summary = new
                true
            }
        }
    }

    private fun themePref(context: Context) = ListPreference(context).apply {
        key = KEY_APP_THEME
        setTitle(R.string.theme_dialog_title)
        setDialogTitle(R.string.theme_dialog_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setEntries(R.array.theme_list_v28) else setEntries(R.array.theme_list)
        setEntryValues(R.array.theme_list_values)
        setDefaultValue(ThemeUtil.DEFAULT_MODE)
        summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any? ->
            if (new is String) {
                applyTheme(new)
            }
            true
        }
    }

    private fun persistentNotificationPref(context: Context): Preference =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Preference(context).apply {
            setTitle(R.string.setting_persistent_notification_oreo)
            setSummary(R.string.setting_persistent_notification_description)
            onPreferenceClickListener = Preference.OnPreferenceClickListener {
                val intent = Intent()
                intent.setAction("android.settings.APP_NOTIFICATION_SETTINGS")
                intent.putExtra("android.provider.extra.APP_PACKAGE", context.packageName)
                context.startActivity(intent)
                true
            }
        }
        // Persistent notification toggle for Android Versions below Oreo
        else SwitchPreference(context).apply {
            isPersistent = false
            isChecked = NotificationHelper.isPersistentNotificationEnabled(context)
            setTitle(R.string.setting_persistent_notification)
            onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any ->
                val isChecked = new as Boolean
                NotificationHelper.setPersistentNotificationEnabled(context, isChecked)
                BackgroundService.instance?.changePersistentNotificationVisibility(isChecked)
                NotificationHelper.setPersistentNotificationEnabled(context, isChecked)
                true
            }
        }

    val activityLauncherWithDevicesByIpRefresh = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        updateDevicesByIpSummary()
    }

    private fun trustedNetworkPref(context: Context) = Preference(context).apply {
        isPersistent = false
        setTitle(R.string.trusted_networks)
        setSummary(R.string.trusted_networks_desc)
        onPreferenceClickListener = Preference.OnPreferenceClickListener {
            activityLauncherWithNetworkRefresh.launch(Intent(context, TrustedNetworksActivity::class.java))
            true
        }
    }

    private lateinit var devicesByIpPref : Preference

    val activityLauncherWithNetworkRefresh = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        context?.let { BackgroundService.ForceRefreshConnections(it) }
    }

    /** Opens activity to configure device by IP when clicked */
    private fun devicesByIpPref(context: Context) = Preference(context).apply {
        devicesByIpPref = this
        isPersistent = false
        setTitle(R.string.custom_device_list)
        updateDevicesByIpSummary()
        onPreferenceClickListener = Preference.OnPreferenceClickListener {
            activityLauncherWithDevicesByIpRefresh.launch(Intent(context, CustomDevicesActivity::class.java))
            true
        }
    }

    private fun updateDevicesByIpSummary() {
        devicesByIpPref.setSummary(getString(
            R.string.custom_devices_settings_summary,
            CustomDevicesActivity.getCustomDeviceList(requireContext()).size
        ))
    }

    private var bluetoothPermissionsDialog: AlertDialog? = null

    private val bluetoothPermissionsLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            results[Manifest.permission.BLUETOOTH_CONNECT] == true &&
            results[Manifest.permission.BLUETOOTH_SCAN] == true) {
            findPreference<SwitchPreference>(KEY_BLUETOOTH_ENABLED)?.isChecked = true // Save the preference before BluetoothLinkProvider reads it
            BackgroundService.ForceRefreshConnections(requireContext()) // Restarts the BluetoothLinkProvider
        }
    }

    private fun bluetoothSupportPref(context: Context) = SwitchPreference(context).apply {
        setDefaultValue(false)
        key = KEY_BLUETOOTH_ENABLED
        setTitle(R.string.enable_bluetooth)
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, newValue: Any ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && newValue as Boolean) {
                val permissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                val permissionsGranted = permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
                if (!permissionsGranted) {
                    bluetoothPermissionsDialog = MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.location_permission_needed_title)
                        .setMessage(R.string.bluetooth_permission_needed_desc)
                        .setPositiveButton(R.string.ok) { _, _ -> bluetoothPermissionsLauncher.launch(permissions) }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                    return@OnPreferenceChangeListener false
                }
            }
            isChecked = newValue as Boolean // Save the preference before BluetoothLinkProvider reads it
            BackgroundService.ForceRefreshConnections(context) // Restarts the BluetoothLinkProvider
            true
        }
    }

    private fun cloudSyncEnabledPref(context: Context) = SwitchPreference(context).apply {
        key = KEY_CLOUD_ENABLED
        setDefaultValue(false)
        title = "Sync Cloud (OCI / WireGuard)"
        summary = "Connect through your Oracle Cloud / umbrelOS relay when away from Bluetooth"
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            val cloudProvider = BackgroundService.instance?.getCloudLinkProvider()
            if (enabled) cloudProvider?.onStart() else cloudProvider?.onStop()
            true
        }
    }

    private fun cloudServerUrlPref(context: Context) = EditTextPreference(context).apply {
        key = KEY_CLOUD_SERVER_URL
        title = "Cloud Server URL"
        dialogTitle = "Sync Cloud Server URL"
        summaryProvider = Preference.SummaryProvider<EditTextPreference> { pref ->
            pref.text?.takeIf { it.isNotBlank() } ?: "e.g. ws://100.x.x.x:8716"
        }
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, _ ->
            BackgroundService.instance?.getCloudLinkProvider()?.onNetworkChange(null)
            true
        }
    }

    private fun cloudRoomTokenPref(context: Context) = EditTextPreference(context).apply {
        key = KEY_CLOUD_ROOM_TOKEN
        title = "Cloud Room Token"
        dialogTitle = "Sync Cloud Room Token"
        summaryProvider = Preference.SummaryProvider<EditTextPreference> { pref ->
            if (pref.text.isNullOrBlank()) "Shared secret token for your devices" else "••••••••"
        }
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, _ ->
            BackgroundService.instance?.getCloudLinkProvider()?.onNetworkChange(null)
            true
        }
    }

    private fun exportLogsPref(context: Context) = Preference(context).apply {
        isPersistent = false
        setTitle(R.string.settings_export_logs)
        setSummary(R.string.settings_export_logs_text)
        onPreferenceClickListener = Preference.OnPreferenceClickListener {
            exportLogs.launch(CreateFileParams("text/plain", "kdeconnect-log.txt"))
            true
        }
    }

    private val exportLogs: ActivityResultLauncher<CreateFileParams> = registerForActivityResult(
        CreateFileResultContract()
    ) { uri: Uri? ->
            val output = uri?.let { context?.contentResolver?.openOutputStream(it) }
                ?: return@registerForActivityResult

            CoroutineScope(Dispatchers.IO).launch {
                val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d"))
                process.inputStream.reader(Charsets.UTF_8).use { reader ->
                    output.writer(Charsets.UTF_8).use { writer ->
                        writer.write("Sync ${BuildConfig.VERSION_NAME}\n")
                        writer.write("Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})\n")
                        reader.copyTo(writer)
                    }
                }
            }
        }

    private fun checkUpdatesPref(context: Context) = Preference(context).apply {
        isPersistent = false
        title = "Check for Updates"
        summary = "Current: ${BuildConfig.VERSION_NAME} • Check GitHub Releases"
        onPreferenceClickListener = Preference.OnPreferenceClickListener {
            summary = "Checking GitHub Releases…"
            CoroutineScope(Dispatchers.IO).launch {
                var latestTag: String? = null
                var releaseUrl = "https://github.com/SvishOps/Sync/releases/latest"
                try {
                    val conn = (URL("https://api.github.com/repos/SvishOps/Sync/releases/latest").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 5000
                        readTimeout = 5000
                        setRequestProperty("Accept", "application/vnd.github+json")
                    }
                    if (conn.responseCode == 200) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        latestTag = json.optString("tag_name", "").ifEmpty { null }
                        val htmlUrl = json.optString("html_url", "")
                        if (htmlUrl.isNotEmpty()) releaseUrl = htmlUrl
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                }

                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    summary = if (latestTag != null) {
                        "Current: ${BuildConfig.VERSION_NAME} • Latest: $latestTag"
                    } else {
                        "Current: ${BuildConfig.VERSION_NAME} • Check GitHub Releases"
                    }
                    val message = if (latestTag != null) {
                        "Latest release on GitHub: $latestTag\nInstalled version: ${BuildConfig.VERSION_NAME}"
                    } else {
                        "Could not fetch latest release info. Open the Sync Releases page in your browser?"
                    }
                    MaterialAlertDialogBuilder(context)
                        .setTitle("Sync Updates")
                        .setMessage(message)
                        .setPositiveButton("Open Releases") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)))
                        }
                        .setNegativeButton(android.R.string.cancel, null)
                        .show()
                }
            }
            true
        }
    }

    private fun moreSettingsPref(context: Context) = Preference(context).apply {
        isPersistent = false
        isSelectable = false
        setTitle(R.string.settings_more_settings_title)
        setSummary(R.string.settings_more_settings_text)
    }

    companion object {
        const val KEY_BLUETOOTH_ENABLED: String = "bluetooth_enabled"
        const val KEY_CLOUD_ENABLED: String = "cloud_enabled"
        const val KEY_CLOUD_SERVER_URL: String = "cloud_server_url"
        const val KEY_CLOUD_ROOM_TOKEN: String = "cloud_room_token"
        const val KEY_APP_THEME: String = "theme_pref"
    }
}
