package com.example.sicita.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.DeviceRequest
import com.example.sicita.utils.ToastManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class AddDeviceActivity : AppCompatActivity() {

    private var deviceToEdit: Device? = null
    private var existingDeviceIds: List<String>? = null

    private lateinit var toolbar: Toolbar
    private lateinit var etDeviceId: TextInputEditText
    private lateinit var tilDeviceId: TextInputLayout
    private lateinit var etLokasi: TextInputEditText
    private lateinit var etDeskripsi: TextInputEditText
    private lateinit var etTinggiSensor: TextInputEditText
    private lateinit var etLatitude: TextInputEditText
    private lateinit var etLongitude: TextInputEditText
    private lateinit var etAmbangBatas: TextInputEditText
    private lateinit var llApiKeySection: MaterialCardView
    private lateinit var btnGenerateApiKey: MaterialButton
    private lateinit var btnRegisterDevice: MaterialButton
    private lateinit var tvApiKeyStatus: TextView
    private lateinit var tvApiKeyTimestamp: TextView
    private lateinit var tvConfigTimestamp: TextView
    private lateinit var tvLegacyApiKeyMessage: TextView

    private val formTextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (deviceToEdit != null) {
                updateSaveButtonVisualState()
            }
        }
    }

    companion object {
        private const val DRAFT_PREFS = "AddDeviceDraftPrefs"
        private const val KEY_DEVICE_ID = "KEY_DEVICE_ID"
        private const val KEY_LOKASI = "KEY_LOKASI"
        private const val KEY_DESKRIPSI = "KEY_DESKRIPSI"
        private const val KEY_TINGGI_SENSOR = "KEY_TINGGI_SENSOR"
        private const val KEY_AMBANG_BATAS = "KEY_AMBANG_BATAS"
        private const val KEY_LATITUDE = "KEY_LATITUDE"
        private const val KEY_LONGITUDE = "KEY_LONGITUDE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_device)

        initializeViews()
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        existingDeviceIds = intent.getStringArrayListExtra("EXISTING_DEVICE_IDS")

        deviceToEdit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("DEVICE_TO_EDIT", Device::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("DEVICE_TO_EDIT")
        }

        setupUI()
        setupInputListeners()

        if (deviceToEdit != null) {
            clearDraft()
            populateForm(deviceToEdit!!)
        } else {
            loadDraft()
        }

        btnRegisterDevice.setOnClickListener { saveDevice() }
        btnGenerateApiKey.setOnClickListener { showGenerateConfirmationDialog() }
    }

    override fun onPause() {
        super.onPause()
        if (deviceToEdit == null) {
            saveDraft()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.add_device_menu, menu)
        val clearButton = menu.findItem(R.id.action_clear_form)
        val revertButton = menu.findItem(R.id.action_revert_changes)
        revertButton.isVisible = (deviceToEdit != null)
        clearButton.isVisible = (deviceToEdit == null)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear_form -> {
                clearFormInputs()
                true
            }
            R.id.action_revert_changes -> {
                revertChanges()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun revertChanges() {
        deviceToEdit?.let {
            populateForm(it)
            ToastManager.show(this, "Perubahan dikembalikan")
        }
    }

    private fun clearFormInputs() {
        etDeviceId.setText("")
        etLokasi.setText("")
        etDeskripsi.setText("")
        etTinggiSensor.setText("")
        etAmbangBatas.setText("")
        etLatitude.setText("")
        etLongitude.setText("")
        tilDeviceId.error = null
        clearDraft()
        ToastManager.show(this, "Form telah dikosongkan")
    }

    private fun hasChanges(): Boolean {
        if (deviceToEdit == null) return true

        val currentLokasi = etLokasi.text.toString().trim()
        val currentDeskripsi = etDeskripsi.text.toString().trim()
        val currentTinggiSensor = etTinggiSensor.text.toString()
        val currentAmbangBatas = etAmbangBatas.text.toString()
        val currentLatitude = etLatitude.text.toString()
        val currentLongitude = etLongitude.text.toString()

        return currentLokasi != (deviceToEdit?.location ?: "") ||
                currentDeskripsi != (deviceToEdit?.description ?: "") ||
                currentTinggiSensor != (deviceToEdit?.sensor_height_cm?.toString() ?: "") ||
                currentAmbangBatas != (deviceToEdit?.alert_threshold_absolute_cm?.toString() ?: "") ||
                currentLatitude != (deviceToEdit?.latitude?.toString() ?: "") ||
                currentLongitude != (deviceToEdit?.longitude?.toString() ?: "")
    }

    private fun updateSaveButtonVisualState() {
        if (hasChanges()) {
            btnRegisterDevice.alpha = 1.0f
        } else {
            btnRegisterDevice.alpha = 0.5f
        }
    }

    private fun setupInputListeners() {
        etLokasi.addTextChangedListener(formTextWatcher)
        etDeskripsi.addTextChangedListener(formTextWatcher)
        etTinggiSensor.addTextChangedListener(formTextWatcher)
        etAmbangBatas.addTextChangedListener(formTextWatcher)
        etLatitude.addTextChangedListener(formTextWatcher)
        etLongitude.addTextChangedListener(formTextWatcher)
    }

    private fun saveDraft() {
        val prefs = getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE).edit()
        prefs.putString(KEY_DEVICE_ID, etDeviceId.text.toString())
        prefs.putString(KEY_LOKASI, etLokasi.text.toString())
        prefs.putString(KEY_DESKRIPSI, etDeskripsi.text.toString())
        prefs.putString(KEY_TINGGI_SENSOR, etTinggiSensor.text.toString())
        prefs.putString(KEY_AMBANG_BATAS, etAmbangBatas.text.toString())
        prefs.putString(KEY_LATITUDE, etLatitude.text.toString())
        prefs.putString(KEY_LONGITUDE, etLongitude.text.toString())
        prefs.apply()
    }

    private fun loadDraft() {
        val prefs = getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE)
        etDeviceId.setText(prefs.getString(KEY_DEVICE_ID, ""))
        etLokasi.setText(prefs.getString(KEY_LOKASI, ""))
        etDeskripsi.setText(prefs.getString(KEY_DESKRIPSI, ""))
        etTinggiSensor.setText(prefs.getString(KEY_TINGGI_SENSOR, ""))
        etAmbangBatas.setText(prefs.getString(KEY_AMBANG_BATAS, ""))
        etLatitude.setText(prefs.getString(KEY_LATITUDE, ""))
        etLongitude.setText(prefs.getString(KEY_LONGITUDE, ""))
    }

    private fun clearDraft() {
        getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun initializeViews() {
        toolbar = findViewById(R.id.toolbar_add_device)
        etDeviceId = findViewById(R.id.etDeviceId)
        tilDeviceId = findViewById(R.id.tilDeviceId)
        etLokasi = findViewById(R.id.etLokasi)
        etDeskripsi = findViewById(R.id.etDeskripsi)
        etTinggiSensor = findViewById(R.id.etTinggiSensor)
        etLatitude = findViewById(R.id.etLatitude)
        etLongitude = findViewById(R.id.etLongitude)
        etAmbangBatas = findViewById(R.id.etAmbangBatas)
        llApiKeySection = findViewById(R.id.llApiKeySection)
        btnGenerateApiKey = findViewById(R.id.btnGenerateApiKey)
        btnRegisterDevice = findViewById(R.id.btnRegisterDevice)
        tvApiKeyStatus = findViewById(R.id.tvApiKeyStatus)
        tvApiKeyTimestamp = findViewById(R.id.tvApiKeyTimestamp)
        tvConfigTimestamp = findViewById(R.id.tvConfigTimestamp)
        tvLegacyApiKeyMessage = findViewById(R.id.tvLegacyApiKeyMessage)
    }

    private fun setupUI() {
        val device = deviceToEdit
        if (device != null) {
            supportActionBar?.title = "Edit Perangkat IoT"
            supportActionBar?.subtitle = device.device_id
            btnRegisterDevice.text = "Simpan Perubahan"
            tilDeviceId.isEnabled = false
            llApiKeySection.visibility = View.VISIBLE
            btnGenerateApiKey.text = "Generate Ulang API Key"
            tvApiKeyStatus.text = "API Key sudah pernah dibuat untuk perangkat ini. Membuat API Key baru akan menggantikan yang lama (jika ada)."
            val hasApiKeyTimestamp = !device.apiKeyUpdatedAt.isNullOrEmpty()
            if (hasApiKeyTimestamp) {
                tvLegacyApiKeyMessage.visibility = View.GONE
                tvApiKeyTimestamp.visibility = View.VISIBLE
                tvApiKeyTimestamp.text = "API Key terakhir di-generate pada: ${formatTimestamp(device.apiKeyUpdatedAt)}"
            } else {
                tvLegacyApiKeyMessage.visibility = View.VISIBLE
                tvApiKeyTimestamp.visibility = View.GONE
            }
            tvConfigTimestamp.visibility = View.VISIBLE
            tvConfigTimestamp.text = "Konfigurasi terakhir diubah pada: ${formatTimestamp(device.updatedAt)}"
        } else {
            supportActionBar?.title = "Tambah Perangkat Baru"
            btnRegisterDevice.text = "Daftarkan Perangkat"
            llApiKeySection.visibility = View.GONE
        }
    }

    private fun formatTimestamp(isoString: String?): String {
        if (isoString.isNullOrEmpty()) return "N/A"
        return try {
            val zonedDateTime = ZonedDateTime.parse(isoString)
            val wibZone = ZoneId.of("Asia/Jakarta")
            val formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy 'pukul' HH.mm", Locale("id", "ID"))
            zonedDateTime.withZoneSameInstant(wibZone).format(formatter)
        } catch (e: Exception) {
            isoString
        }
    }

    private fun populateForm(device: Device) {
        etDeviceId.setText(device.device_id)
        etLokasi.setText(device.location ?: "")
        etDeskripsi.setText(device.description ?: "")
        etTinggiSensor.setText(device.sensor_height_cm?.toString() ?: "")
        etLatitude.setText(device.latitude?.toString() ?: "")
        etLongitude.setText(device.longitude?.toString() ?: "")
        etAmbangBatas.setText(device.alert_threshold_absolute_cm?.toString() ?: "")
        updateSaveButtonVisualState()
    }

    private fun showGenerateConfirmationDialog() {
        AlertDialog.Builder(this, R.style.App_Theme_AlertDialog)
            .setTitle("Konfirmasi Generate API Key")
            .setMessage("Apakah Anda yakin ingin membuat API Key baru? Kunci yang lama (jika ada) akan diganti dan tidak bisa digunakan lagi.")
            .setIcon(R.drawable.ic_key)
            .setPositiveButton("Ya, Generate") { _, _ -> generateApiKey() }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun generateApiKey() {
        if (!isNetworkAvailable()) {
            ToastManager.show(this, "Tidak ada koneksi internet")
            return
        }
        val deviceId = deviceToEdit?.device_id ?: return

        lifecycleScope.launch {
            try {
                val token = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE).getString("jwt_token", null)
                if (token == null) {
                    ToastManager.show(this@AddDeviceActivity, "Sesi tidak valid.")
                    return@launch
                }
                val authToken = "Bearer $token"
                val response = withContext(Dispatchers.IO) {
                    ApiClient.apiService.generateApiKey(authToken, deviceId)
                }
                if (response.isSuccessful) {
                    response.body()?.apiKey?.let { newApiKey ->
                        val newTimestamp = ZonedDateTime.now()
                        val formattedTimestamp = formatTimestamp(newTimestamp.toString())
                        tvApiKeyTimestamp.text = "API Key terakhir di-generate pada: $formattedTimestamp"
                        tvApiKeyTimestamp.visibility = View.VISIBLE
                        tvLegacyApiKeyMessage.visibility = View.GONE
                        deviceToEdit = deviceToEdit?.copy(apiKeyUpdatedAt = newTimestamp.toString())
                        setResult(Activity.RESULT_OK)
                        showApiKeyDialog(newApiKey)
                    } ?: ToastManager.show(this@AddDeviceActivity, "Gagal mendapatkan API Key dari server.", android.widget.Toast.LENGTH_LONG)
                } else {
                    ToastManager.show(this@AddDeviceActivity, "Gagal membuat API Key: Server Error.", android.widget.Toast.LENGTH_LONG)
                }
            } catch (e: Exception) {
                ToastManager.show(this@AddDeviceActivity, "Error: ${e.message}", android.widget.Toast.LENGTH_LONG)
            }
        }
    }

    private fun showApiKeyDialog(apiKey: String) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_api_key, null)
        val tvApiKey: TextView = dialogView.findViewById(R.id.tvDialogApiKey)
        tvApiKey.text = apiKey
        val dialog = AlertDialog.Builder(this, R.style.App_Theme_AlertDialog)
            .setView(dialogView)
            .setCancelable(false)
            .setPositiveButton("Salin", null)
            .setNegativeButton("Tutup") { dialogInterface, _ ->
                dialogInterface.dismiss()
            }
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("API Key", apiKey)
            clipboard.setPrimaryClip(clip)
            ToastManager.show(this, "API Key disalin ke clipboard")
        }
    }

    private fun saveDevice() {
        if (deviceToEdit != null && !hasChanges()) {
            ToastManager.show(this, "Tidak ada perubahan untuk disimpan")
            return
        }

        if (!isNetworkAvailable()) {
            val errorMessage = if (deviceToEdit != null) "Gagal memperbarui: Tidak ada koneksi internet" else "Gagal menambahkan: Tidak ada koneksi internet"
            ToastManager.show(this, errorMessage, android.widget.Toast.LENGTH_LONG)
            return
        }
        val deviceId = etDeviceId.text.toString().trim()

        if (deviceId.isEmpty()) {
            tilDeviceId.error = "Device ID tidak boleh kosong"
            return
        }
        if (deviceId.length < 3) {
            tilDeviceId.error = "Device ID minimal 3 karakter"
            return
        }
        if (deviceToEdit == null && existingDeviceIds?.contains(deviceId) == true) {
            tilDeviceId.error = "Device ID ini sudah digunakan."
            return
        }
        tilDeviceId.error = null

        val deviceRequestData = DeviceRequest(
            deviceId = deviceId,
            name = deviceId,
            location = etLokasi.text.toString().trim().takeIf { it.isNotEmpty() },
            description = etDeskripsi.text.toString().trim().takeIf { it.isNotEmpty() },
            sensorHeight = etTinggiSensor.text.toString().toFloatOrNull(),
            latitude = etLatitude.text.toString().toDoubleOrNull(),
            longitude = etLongitude.text.toString().toDoubleOrNull(),
            alertThresholdPercentage = null,
            alertThresholdAbsolute = etAmbangBatas.text.toString().toFloatOrNull()
        )

        lifecycleScope.launch {
            try {
                val token = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE).getString("jwt_token", null)
                if (token == null) {
                    ToastManager.show(this@AddDeviceActivity, "Sesi tidak valid.")
                    return@launch
                }
                val authToken = "Bearer $token"

                if (deviceToEdit != null) {
                    val response = withContext(Dispatchers.IO) {
                        ApiClient.apiService.updateDevice(authToken, deviceToEdit!!.device_id, deviceRequestData)
                    }
                    if (response.isSuccessful) {
                        ToastManager.show(this@AddDeviceActivity, "Perubahan berhasil disimpan.")
                        setResult(Activity.RESULT_OK)
                        finish()
                    } else {
                        ToastManager.show(this@AddDeviceActivity, "Error: ${response.errorBody()?.string()}", android.widget.Toast.LENGTH_LONG)
                    }
                } else {
                    val response = withContext(Dispatchers.IO) {
                        ApiClient.apiService.createDevice(authToken, deviceRequestData)
                    }
                    if (response.isSuccessful) {
                        clearDraft()
                        showSuccessAndGuideDialog()
                    } else {
                        ToastManager.show(this@AddDeviceActivity, "Error: ${response.errorBody()?.string()}", android.widget.Toast.LENGTH_LONG)
                    }
                }
            } catch (e: Exception) {
                ToastManager.show(this@AddDeviceActivity, "Operasi gagal: ${e.message}", android.widget.Toast.LENGTH_LONG)
            }
        }
    }

    private fun showSuccessAndGuideDialog() {
        AlertDialog.Builder(this, R.style.App_Theme_AlertDialog)
            .setTitle("Perangkat Berhasil Didaftarkan")
            .setMessage("Langkah selanjutnya: Buka kembali perangkat ini dari menu 'Edit' untuk men-generate API Key.")
            .setIcon(R.drawable.ic_check_circle)
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ ->
                setResult(Activity.RESULT_OK)
                finish()
            }
            .show()
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}