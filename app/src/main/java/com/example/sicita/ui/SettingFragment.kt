package com.example.sicita.ui

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.cardview.widget.CardView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.ChangePasswordRequest
import com.example.sicita.data.network.request.UpdateProfileRequest
import com.example.sicita.utils.ToastManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch
import org.json.JSONObject

class SettingsFragment : Fragment() {

    private val TAG = "SettingsFragment"
    private var isTestAlarmPlaying = false

    // ViewModel
    private val sharedViewModel: SharedViewModel by activityViewModels()

    // Views
    private lateinit var etUsername: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var tilUsername: TextInputLayout
    private lateinit var btnSaveUsername: CardView
    private lateinit var etCurrentPassword: TextInputEditText
    private lateinit var etNewPassword: TextInputEditText
    private lateinit var etConfirmNewPassword: TextInputEditText
    private lateinit var btnChangePassword: CardView
    private lateinit var switchTheme: SwitchMaterial
    private lateinit var btnLogout: MaterialButton
    private lateinit var switchNotifications: SwitchMaterial
    private lateinit var btnTestNotification: MaterialButton
    private lateinit var seekBarVolume: SeekBar
    private lateinit var tvVolumeValue: TextView
    private lateinit var btnMuteToggle: ImageButton
    private lateinit var tvBatteryStatus: TextView
    private lateinit var btnOpenBatterySettings: CardView
    private lateinit var btnOpenAutostartSettings: CardView
    private lateinit var floodAlarmOptionsGroup: LinearLayout
    private lateinit var advancedPermissionOptionsGroup: LinearLayout
    private lateinit var perDeviceOptionsGroup: LinearLayout
    private lateinit var deviceNotificationListContainer: LinearLayout
    private lateinit var tvOfflineWarning: TextView // NEW: View for offline warning

    private var lastNonMuteVolume: Int = 100

    // NEW: For real-time network monitoring
    private lateinit var connectivityManager: ConnectivityManager
    private lateinit var networkCallback: ConnectivityManager.NetworkCallback

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                handleNotificationSwitch(true)
                ToastManager.show(requireContext(), "Notifikasi diaktifkan.")
            } else {
                switchNotifications.isChecked = false
                ToastManager.show(requireContext(), "Izin notifikasi ditolak.")
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializeViews(view)
        setupNetworkCallback() // NEW: Set up the network listener
        loadPreferences()
        setupListeners()
        updateVisibility()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        checkBatteryOptimizationStatus()
        // NEW: Register the network listener and perform an initial check
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        updateDeviceSwitchesState(isNetworkAvailable(requireContext()))
    }

    override fun onPause() {
        super.onPause()
        if (isTestAlarmPlaying) {
            stopTestAlarm()
        }
        // NEW: Unregister the listener to prevent memory leaks
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }

    private fun initializeViews(view: View) {
        etUsername = view.findViewById(R.id.etUsername)
        etEmail = view.findViewById(R.id.etEmail)
        tilUsername = view.findViewById(R.id.tilUsername)
        btnSaveUsername = view.findViewById(R.id.btnSaveUsername)
        etCurrentPassword = view.findViewById(R.id.etCurrentPassword)
        etNewPassword = view.findViewById(R.id.etNewPassword)
        etConfirmNewPassword = view.findViewById(R.id.etConfirmNewPassword)
        btnChangePassword = view.findViewById(R.id.btnChangePassword)
        switchTheme = view.findViewById(R.id.switchTheme)
        btnLogout = view.findViewById(R.id.btnLogout)
        switchNotifications = view.findViewById(R.id.switchNotifications)
        btnTestNotification = view.findViewById(R.id.btnTestNotification)
        seekBarVolume = view.findViewById(R.id.seekBarVolume)
        tvVolumeValue = view.findViewById(R.id.tvVolumeValue)
        btnMuteToggle = view.findViewById(R.id.btnMuteToggle)
        tvBatteryStatus = view.findViewById(R.id.tvBatteryStatus)
        btnOpenBatterySettings = view.findViewById(R.id.btnOpenBatterySettings)
        btnOpenAutostartSettings = view.findViewById(R.id.btnOpenAutostartSettings)
        floodAlarmOptionsGroup = view.findViewById(R.id.flood_alarm_options_group)
        advancedPermissionOptionsGroup = view.findViewById(R.id.advanced_permission_options_group)
        perDeviceOptionsGroup = view.findViewById(R.id.per_device_options_group)
        deviceNotificationListContainer = view.findViewById(R.id.device_notification_list_container)
        tvOfflineWarning = view.findViewById(R.id.tv_offline_warning) // NEW: Initialize offline warning TextView
    }

    /**
     * NEW: Sets up the real-time network state listener.
     */
    private fun setupNetworkCallback() {
        connectivityManager = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            // When network is available
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                activity?.runOnUiThread {
                    updateDeviceSwitchesState(true)
                }
            }
            // When network is lost
            override fun onLost(network: Network) {
                super.onLost(network)
                activity?.runOnUiThread {
                    updateDeviceSwitchesState(false)
                }
            }
        }
    }

    /**
     * NEW: Centralized function to enable/disable switches and show/hide warning.
     * This function is called by the network callback.
     */
    private fun updateDeviceSwitchesState(isOnline: Boolean) {
        tvOfflineWarning.visibility = if (isOnline) View.GONE else View.VISIBLE
        // Loop through all child views in the container
        for (i in 0 until deviceNotificationListContainer.childCount) {
            val child = deviceNotificationListContainer.getChildAt(i)
            // Only affect the switches, not other views like TextViews
            if (child is SwitchMaterial) {
                child.isEnabled = isOnline
            }
        }
    }

    private fun setupListeners() {
        // ... (All other listeners remain unchanged)
        switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                checkNotificationPermission()
            } else {
                handleNotificationSwitch(false)
            }
            updateVisibility()
        }

        btnMuteToggle.setOnClickListener {
            val currentVolume = seekBarVolume.progress
            if (currentVolume > 0) {
                lastNonMuteVolume = currentVolume
                seekBarVolume.progress = 0
                ToastManager.show(requireContext(), "Suara alarm dibisukan.")
            } else {
                seekBarVolume.progress = lastNonMuteVolume
                ToastManager.show(requireContext(), "Suara alarm diaktifkan kembali.")
            }
            val newVolume = seekBarVolume.progress
            tvVolumeValue.text = "$newVolume%"
            updateMuteButtonIcon(newVolume)
            saveVolumePreference(newVolume)
        }

        seekBarVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    tvVolumeValue.text = "$progress%"
                    updateMuteButtonIcon(progress)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                val finalProgress = seekBar?.progress ?: 100
                if (finalProgress > 0) {
                    lastNonMuteVolume = finalProgress
                }
                saveVolumePreference(finalProgress)
            }
        })

        btnTestNotification.setOnClickListener {
            if (NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) {
                startTestAlarm()
            } else {
                ToastManager.show(requireContext(), "Izin notifikasi sistem belum diberikan.", Toast.LENGTH_LONG)
            }
        }

        btnOpenBatterySettings.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent = Intent().apply {
                    action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                    data = Uri.fromParts("package", requireActivity().packageName, null)
                }
                if (intent.resolveActivity(requireActivity().packageManager) != null) {
                    startActivity(intent)
                } else {
                    ToastManager.show(requireContext(), "Tidak dapat membuka pengaturan baterai secara otomatis.")
                }
            } else {
                ToastManager.show(requireContext(), "Fitur ini hanya tersedia di Android 6.0 ke atas.")
            }
        }

        btnOpenAutostartSettings.setOnClickListener { openAutostartSettings() }
        btnSaveUsername.setOnClickListener { handleUpdateUsername() }
        btnChangePassword.setOnClickListener { handleChangePassword() }
        btnLogout.setOnClickListener { logoutUser() }
        switchTheme.setOnCheckedChangeListener { _, isChecked ->
            val newMode = if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            saveThemePreference(newMode)
            AppCompatDelegate.setDefaultNightMode(newMode)
        }
    }

    private fun observeViewModel() {
        sharedViewModel.devices.observe(viewLifecycleOwner) { devices ->
            if (devices != null) {
                populateDeviceNotificationList(devices)
            }
        }
    }

    private fun updateVisibility() {
        val isNotificationsOn = switchNotifications.isChecked

        perDeviceOptionsGroup.visibility = if (isNotificationsOn) View.VISIBLE else View.GONE
        floodAlarmOptionsGroup.visibility = if (isNotificationsOn) View.VISIBLE else View.GONE
        advancedPermissionOptionsGroup.visibility = if (isNotificationsOn) View.VISIBLE else View.GONE
    }

    private fun handleNotificationSwitch(isEnabled: Boolean) {
        saveNotificationPreference(isEnabled)
        if (isEnabled) {
            val prefs = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            val dialogShown = prefs.getBoolean("permission_info_dialog_shown", false)
            if (!dialogShown) {
                showPermissionInfoDialog()
                prefs.edit().putBoolean("permission_info_dialog_shown", true).apply()
            }
        }
    }

    private fun showPermissionInfoDialog() {
        // ... (function unchanged)
        val customView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_permission_info, null, false)
        MaterialAlertDialogBuilder(requireContext())
            .setView(customView)
            .setPositiveButton("Buka Izin Baterai") { dialog, _ ->
                btnOpenBatterySettings.performClick()
                dialog.dismiss()
            }
            .setNegativeButton("Buka Izin Autostart") { dialog, _ ->
                btnOpenAutostartSettings.performClick()
                dialog.dismiss()
            }
            .setNeutralButton("Nanti Saja") { dialog, _ ->
                dialog.dismiss()
            }
            .setCancelable(false)
            .show()
    }

    private fun checkNotificationPermission() {
        // ... (function unchanged)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                handleNotificationSwitch(true)
            }
        } else {
            handleNotificationSwitch(true)
        }
    }

    private fun loadPreferences() {
        // ... (function unchanged)
        val authPref = requireActivity().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val currentUsername = authPref.getString("username", "Pengguna")
        etUsername.setText(currentUsername)
        tilUsername.hint = "Username ($currentUsername)"
        etEmail.setText(authPref.getString("email", "email@tidakditemukan.com"))

        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        switchTheme.isChecked = currentNightMode == Configuration.UI_MODE_NIGHT_YES

        val settingsPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val notificationsAllowedBySystem = NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()
        val notificationsEnabledByUser = settingsPref.getBoolean("notifications_enabled", false)
        val isEffectivelyEnabled = notificationsAllowedBySystem && notificationsEnabledByUser
        switchNotifications.isChecked = isEffectivelyEnabled

        val savedVolume = settingsPref.getInt("alarm_volume", 100)
        seekBarVolume.progress = savedVolume
        tvVolumeValue.text = "$savedVolume%"
        if (savedVolume > 0) {
            lastNonMuteVolume = savedVolume
        }
        updateMuteButtonIcon(savedVolume)

        updateVisibility()
    }

    /**
     * MODIFIED: This function now only populates the list. The enabled/disabled state
     * is handled by the new `updateDeviceSwitchesState` function and the network callback.
     */
    private fun populateDeviceNotificationList(devices: List<Device>) {
        deviceNotificationListContainer.removeAllViews()
        val enabledDeviceIds = loadEnabledDeviceIds()
        val isOnline = isNetworkAvailable(requireContext()) // Initial check

        if (devices.isEmpty()) {
            val noDeviceText = TextView(requireContext()).apply {
                text = "Tidak ada perangkat terdaftar."
                setTextColor(ContextCompat.getColor(requireContext(), com.google.android.material.R.color.material_on_surface_disabled))
            }
            deviceNotificationListContainer.addView(noDeviceText)
            return
        }

        devices.forEach { device ->
            val switch = SwitchMaterial(requireContext()).apply {
                text = device.name ?: device.device_id
                isChecked = enabledDeviceIds.contains(device.device_id)
                id = View.generateViewId()
                isEnabled = isOnline // Set initial state
            }

            switch.setOnCheckedChangeListener { _, isChecked ->
                val currentIds = loadEnabledDeviceIds().toMutableSet()
                if (isChecked) {
                    currentIds.add(device.device_id)
                } else {
                    currentIds.remove(device.device_id)
                }
                saveEnabledDeviceIds(currentIds)
                sharedViewModel.updateDeviceNotificationPreferences(currentIds.toList())
            }
            deviceNotificationListContainer.addView(switch)
        }

        // After populating, ensure the UI state is correct
        updateDeviceSwitchesState(isOnline)
    }

    // ... (All other functions from saveEnabledDeviceIds to logoutUser remain the same)
    private fun saveEnabledDeviceIds(ids: Set<String>) {
        val sharedPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putStringSet("enabled_notification_device_ids", ids)
            apply()
        }
    }

    private fun loadEnabledDeviceIds(): Set<String> {
        val sharedPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        if (sharedPref.contains("enabled_notification_device_ids")) {
            return sharedPref.getStringSet("enabled_notification_device_ids", emptySet()) ?: emptySet()
        } else {
            return sharedViewModel.devices.value?.map { it.device_id }?.toSet() ?: emptySet()
        }
    }

    private fun updateMuteButtonIcon(volume: Int) {
        if (volume == 0) {
            btnMuteToggle.setImageResource(R.drawable.ic_volume_off)
        } else {
            btnMuteToggle.setImageResource(R.drawable.ic_volume_up)
        }
    }

    private fun startTestAlarm() {
        NotificationUtils.sendTestNotificationWithLoopingSound(requireContext())
        isTestAlarmPlaying = true
    }

    private fun stopTestAlarm() {
        val alarmIntent = Intent(requireContext(), AlarmSoundService::class.java).apply {
            action = AlarmSoundService.ACTION_STOP
        }
        requireContext().startService(alarmIntent)

        val notificationManager = requireContext().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(-2)

        isTestAlarmPlaying = false
    }

    private fun openAutostartSettings() {
        val intents = listOf(
            Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
            Intent().setComponent(ComponentName("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity")),
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")),
            Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")),
            Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")),
            Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")),
            Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
            Intent().setComponent(ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity")).setData(Uri.parse("mobilemanager://function/entry/AutoStart"))
        )
        var didStartActivity = false
        for (intent in intents) {
            if (requireActivity().packageManager.resolveActivity(intent, 0) != null) {
                try {
                    startActivity(intent)
                    didStartActivity = true
                    break
                } catch (e: Exception) {
                    Log.e(TAG, "Gagal membuka pengaturan autostart untuk intent: $intent", e)
                }
            }
        }
        if (!didStartActivity) {
            ToastManager.show(requireContext(), "Tidak dapat membuka pengaturan 'Autostart' secara otomatis. Silakan cari di Pengaturan > Aplikasi.", Toast.LENGTH_LONG)
        }
    }

    private fun checkBatteryOptimizationStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = requireContext().getSystemService(Context.POWER_SERVICE) as PowerManager
            val packageName = requireContext().packageName
            if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
                tvBatteryStatus.text = "Tidak Dibatasi"
                tvBatteryStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_online))
            } else {
                tvBatteryStatus.text = "Dibatasi (Disarankan Ubah)"
                tvBatteryStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_offline))
            }
        } else {
            tvBatteryStatus.text = "Aktif (Versi Android Lama)"
            tvBatteryStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_online))
        }
    }

    private fun handleUpdateUsername() {
        if (!isNetworkAvailable(requireContext())) {
            ToastManager.show(requireContext(), "Tidak ada koneksi internet.")
            return
        }
        val newUsername = etUsername.text.toString().trim()
        val sharedPref = requireActivity().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val currentUsername = sharedPref.getString("username", null)
        if (newUsername == currentUsername) {
            ToastManager.show(requireContext(), "Username baru tidak boleh sama dengan username saat ini.")
            return
        }
        if (newUsername.isEmpty()) {
            ToastManager.show(requireContext(), "Username tidak boleh kosong.")
            return
        }
        val token = "Bearer " + sharedPref.getString("jwt_token", null)
        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.updateUserProfile(token, UpdateProfileRequest(newUsername))
                if (response.isSuccessful) {
                    sharedPref.edit().putString("username", newUsername).apply()
                    ToastManager.show(requireContext(), "Username berhasil diperbarui.")
                    tilUsername.hint = "Username ($newUsername)"
                } else {
                    val errorBody = response.errorBody()?.string()
                    var errorMessage = "Gagal memperbarui username."
                    if (errorBody != null) {
                        try {
                            val jsonObj = JSONObject(errorBody)
                            errorMessage = jsonObj.getString("message")
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing JSON: $errorBody")
                        }
                    }
                    ToastManager.show(requireContext(), errorMessage, Toast.LENGTH_LONG)
                }
            } catch (e: Exception) {
                ToastManager.show(requireContext(), "Terjadi kesalahan. Periksa koneksi internet Anda.")
            }
        }
    }

    private fun handleChangePassword() {
        if (!isNetworkAvailable(requireContext())) {
            ToastManager.show(requireContext(), "Tidak ada koneksi internet.")
            return
        }
        val currentPassword = etCurrentPassword.text.toString()
        val newPassword = etNewPassword.text.toString()
        val confirmPassword = etConfirmNewPassword.text.toString()
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            ToastManager.show(requireContext(), "Semua kolom password harus diisi.")
            return
        }
        if (newPassword != confirmPassword) {
            ToastManager.show(requireContext(), "Password baru dan konfirmasi tidak cocok.")
            return
        }
        if (newPassword.length < 6) {
            ToastManager.show(requireContext(), "Password baru minimal harus 6 karakter.")
            return
        }
        val sharedPref = requireActivity().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val token = "Bearer " + sharedPref.getString("jwt_token", null)
        lifecycleScope.launch {
            try {
                val request = ChangePasswordRequest(currentPassword, newPassword)
                val response = ApiClient.apiService.changePassword(token, request)
                if (response.isSuccessful) {
                    ToastManager.show(requireContext(), "Password berhasil diubah. Silakan login kembali.", Toast.LENGTH_LONG)
                    logoutUser()
                } else {
                    val errorBody = response.errorBody()?.string()
                    var errorMessage = "Gagal mengubah password."
                    if (errorBody != null) {
                        try {
                            val jsonObj = JSONObject(errorBody)
                            errorMessage = jsonObj.getString("message")
                        } catch (e: Exception) {
                            errorMessage = "Gagal mengubah password. Pastikan password saat ini benar."
                            Log.e(TAG, "Error parsing JSON di ubah password: $errorBody")
                        }
                    }
                    ToastManager.show(requireContext(), errorMessage, Toast.LENGTH_LONG)
                }
            } catch (e: Exception) {
                ToastManager.show(requireContext(), "Terjadi kesalahan. Periksa koneksi internet Anda.")
            }
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun saveThemePreference(themeMode: Int) {
        val sharedPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putInt("theme_mode", themeMode)
            apply()
        }
    }

    private fun saveNotificationPreference(isEnabled: Boolean) {
        val sharedPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putBoolean("notifications_enabled", isEnabled)
            apply()
        }
    }

    private fun saveVolumePreference(volume: Int) {
        val sharedPref = requireActivity().getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putInt("alarm_volume", volume)
            apply()
        }
    }

    private fun logoutUser() {
        val sharedPref = requireActivity().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            clear()
            apply()
        }
        val intent = Intent(requireContext(), LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        requireActivity().finish()
    }
}