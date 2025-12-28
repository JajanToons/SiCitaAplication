package com.example.sicita.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Matrix
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.sicita.data.local.AppDatabase
import com.example.sicita.data.local.DeviceEntity
import com.example.sicita.data.local.FloodAlertEntity
import com.example.sicita.data.local.SensorDataEntity
import com.example.sicita.data.local.toEntity
import com.example.sicita.data.local.toModel
import com.example.sicita.data.models.Alert
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.SensorData
import com.example.sicita.data.models.toModel
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.NotificationSubscriptionRequest
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DeviceChartState(
    val zoomMatrix: Matrix,
    val highlightedTimestamp: String?,
    val highlightedValue: Float?
)

class SharedViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val deviceDao = db.deviceDao()
    private val sensorDataDao = db.sensorDataDao()
    private val floodAlertDao = db.floodAlertDao()
    private val alertHistoryDao = db.alertHistoryDao()

    private val filterPrefs: SharedPreferences = application.getSharedPreferences("filter_prefs", Context.MODE_PRIVATE)
    private val alertFilterPrefs: SharedPreferences = application.getSharedPreferences("alert_history_filters", Context.MODE_PRIVATE)

    private val _devices = MutableLiveData<List<Device>?>()
    val devices: LiveData<List<Device>?> = _devices
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    val searchQuery = MutableLiveData<String?>()
    private val _pullToRefreshSuccess = MutableLiveData<Boolean?>()
    val pullToRefreshSuccess: LiveData<Boolean?> = _pullToRefreshSuccess
    private val _pullToRefreshFailure = MutableLiveData<Boolean?>()
    val pullToRefreshFailure: LiveData<Boolean?> = _pullToRefreshFailure

    private val _alertHistory = MutableLiveData<List<Alert>>()
    val alertHistory: LiveData<List<Alert>> = _alertHistory
    private val _isHistoryLoading = MutableLiveData<Boolean>()
    val isHistoryLoading: LiveData<Boolean> = _isHistoryLoading
    private val _historyError = MutableLiveData<String?>()
    val historyError: LiveData<String?> = _historyError

    private val _isHistoryOffline = MutableLiveData<Boolean>()
    val isHistoryOffline: LiveData<Boolean> = _isHistoryOffline

    var selectedHistoryDeviceId: String?
        get() = filterPrefs.getString("selectedHistoryDeviceId", null)
        private set(value) = filterPrefs.edit().putString("selectedHistoryDeviceId", value).apply()

    var historyTimeRange: String
        get() {
            val key = "historyTimeRange_${selectedHistoryDeviceId}"
            return filterPrefs.getString(key, "all") ?: "all"
        }
        set(value) {
            val key = "historyTimeRange_${selectedHistoryDeviceId}"
            filterPrefs.edit().putString(key, value).apply()
        }

    var historySortOrder: String
        get() {
            val key = "historySortOrder_${selectedHistoryDeviceId}"
            return filterPrefs.getString(key, "ASC") ?: "ASC"
        }
        set(value) {
            val key = "historySortOrder_${selectedHistoryDeviceId}"
            filterPrefs.edit().putString(key, value).apply()
        }

    var historySelectedStartDate: String?
        get() {
            val key = "historySelectedStartDate_${selectedHistoryDeviceId}"
            return filterPrefs.getString(key, null)
        }
        set(value) {
            val key = "historySelectedStartDate_${selectedHistoryDeviceId}"
            filterPrefs.edit().putString(key, value).apply()
        }

    var historySelectedEndDate: String?
        get() {
            val key = "historySelectedEndDate_${selectedHistoryDeviceId}"
            return filterPrefs.getString(key, null)
        }
        set(value) {
            val key = "historySelectedEndDate_${selectedHistoryDeviceId}"
            filterPrefs.edit().putString(key, value).apply()
        }

    var tableTimeRange: String
        get() = filterPrefs.getString("history_table_time_range", "all") ?: "all"
        set(value) = filterPrefs.edit().putString("history_table_time_range", value).apply()

    var tableSortOrder: String
        get() = filterPrefs.getString("history_table_sort_order", "DESC") ?: "DESC"
        set(value) = filterPrefs.edit().putString("history_table_sort_order", value).apply()

    var tableSelectedStartDate: String?
        get() = filterPrefs.getString("history_table_start_date", null)
        set(value) = filterPrefs.edit().putString("history_table_start_date", value).apply()

    var tableSelectedEndDate: String?
        get() = filterPrefs.getString("history_table_end_date", null)
        set(value) = filterPrefs.edit().putString("history_table_end_date", value).apply()

    private val _isOfflineMode = MutableLiveData<Boolean>(false)
    val isOfflineMode: LiveData<Boolean> = _isOfflineMode
    private val _historyRefreshSuccess = MutableLiveData<Boolean?>()
    val historyRefreshSuccess: LiveData<Boolean?> = _historyRefreshSuccess

    private val _historyRefreshFailure = MutableLiveData<Boolean?>()
    val historyRefreshFailure: LiveData<Boolean?> = _historyRefreshFailure

    /**
     * Fungsi yang disempurnakan.
     * 1. Mendaftarkan token FCM perangkat ini ke backend.
     * 2. Mengatur preferensi agar token ini menerima notifikasi dari SEMUA perangkat yang ada.
     */
    fun subscribeToAllDeviceNotifications() {
        val currentDevices = _devices.value
        if (currentDevices.isNullOrEmpty()) {
            Log.w("SharedViewModel", "Tidak ada perangkat, proses langganan notifikasi dilewati.")
            return
        }

        viewModelScope.launch {
            try {
                // Langkah 1: Dapatkan token FCM dan daftarkan ke backend
                val fcmToken = FirebaseMessaging.getInstance().token.await()
                if (fcmToken.isNullOrEmpty()) {
                    Log.e("SharedViewModel", "Gagal mendapatkan FCM Token dari perangkat.")
                    _error.postValue("Gagal mendaftarkan notifikasi (token tidak valid).")
                    return@launch
                }
                Log.d("SharedViewModel", "FCM Token didapatkan: $fcmToken")

                // Kirim token ke endpoint /subscribe
                // Body hanya berisi fcmToken, deviceIds akan null secara default
                val subscribeRequest = NotificationSubscriptionRequest(fcmToken = fcmToken)
                val subscribeResponse = ApiClient.apiService.subscribeMobileDevice(subscribeRequest)

                if (!subscribeResponse.isSuccessful) {
                    val errorBody = subscribeResponse.errorBody()?.string()
                    Log.e("SharedViewModel", "Gagal mendaftarkan FCM Token ke backend. Kode: ${subscribeResponse.code()}, Body: $errorBody")
                    _error.postValue("Gagal mendaftarkan perangkat untuk notifikasi.")
                    return@launch
                }
                Log.i("SharedViewModel", "FCM Token berhasil terdaftar di backend.")

                // Langkah 2: Atur preferensi notifikasi untuk token yang sudah terdaftar
                val userToken = getToken()
                if (userToken == null) {
                    _error.postValue("Sesi tidak valid untuk mengatur preferensi notifikasi.")
                    return@launch
                }

                val allDeviceIds = currentDevices.map { it.device_id }

                // Kirim request lagi dengan fcmToken DAN daftar semua device ID
                val preferencesRequest = NotificationSubscriptionRequest(
                    fcmToken = fcmToken,
                    deviceIds = allDeviceIds
                )

                val preferencesResponse = ApiClient.apiService.updateNotificationPreferences("Bearer $userToken", preferencesRequest)

                if (preferencesResponse.isSuccessful) {
                    Log.i("SharedViewModel", "Berhasil SINKRONISASI preferensi notifikasi ke backend untuk semua perangkat.")
                } else {
                    val errorBody = preferencesResponse.errorBody()?.string()
                    Log.e("SharedViewModel", "Gagal SINKRONISASI preferensi notifikasi. Kode: ${preferencesResponse.code()}, Body: $errorBody")
                    _error.postValue("Gagal sinkronisasi preferensi notifikasi.")
                }

            } catch (e: Exception) {
                Log.e("SharedViewModel", "Error kritis saat proses langganan notifikasi", e)
                // ## Logic Change: More user-friendly error message.
                _error.postValue("Terjadi kesalahan saat sinkronisasi notifikasi.")
            }
        }
    }

    fun updateDeviceNotificationPreferences(enabledDeviceIds: List<String>) {
        viewModelScope.launch {
            try {
                val fcmToken = FirebaseMessaging.getInstance().token.await()
                if (fcmToken.isNullOrEmpty()) {
                    Log.e("SharedViewModel", "FCM Token tidak ditemukan saat update preferensi.")
                    _error.postValue("Gagal sinkronisasi (token tidak valid).")
                    return@launch
                }

                val userToken = getToken()
                if (userToken == null) {
                    _error.postValue("Sesi tidak valid untuk update preferensi.")
                    return@launch
                }

                val request = NotificationSubscriptionRequest(
                    fcmToken = fcmToken,
                    deviceIds = enabledDeviceIds
                )

                val response = ApiClient.apiService.updateNotificationPreferences("Bearer $userToken", request)

                if (response.isSuccessful) {
                    Log.i("SharedViewModel", "Berhasil sinkronisasi preferensi notifikasi untuk ${enabledDeviceIds.size} perangkat.")
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("SharedViewModel", "Gagal sinkronisasi preferensi notifikasi. Kode: ${response.code()}, Body: $errorBody")
                    _error.postValue("Gagal sinkronisasi preferensi notifikasi.")
                }
            } catch (e: Exception) {
                Log.e("SharedViewModel", "Error saat sinkronisasi preferensi notifikasi", e)
                // ## Logic Change: More user-friendly error message.
                _error.postValue("Terjadi kesalahan saat sinkronisasi preferensi.")
            }
        }
    }

    fun onHistoryRefreshFailureShown() {
        _historyRefreshFailure.value = null
    }

    fun saveAlertTimeRange(deviceId: String, range: String) {
        alertFilterPrefs.edit().putString("time_range_$deviceId", range).apply()
    }
    fun getAlertTimeRange(deviceId: String): String {
        return alertFilterPrefs.getString("time_range_$deviceId", "all") ?: "all"
    }

    fun saveAlertStartDate(deviceId: String, date: String?) {
        alertFilterPrefs.edit().putString("start_date_$deviceId", date).apply()
    }
    fun getAlertStartDate(deviceId: String): String? {
        return alertFilterPrefs.getString("start_date_$deviceId", null)
    }

    fun saveAlertEndDate(deviceId: String, date: String?) {
        alertFilterPrefs.edit().putString("end_date_$deviceId", date).apply()
    }
    fun getAlertEndDate(deviceId: String): String? {
        return alertFilterPrefs.getString("end_date_$deviceId", null)
    }

    fun saveAlertSortOrder(deviceId: String, order: String) {
        alertFilterPrefs.edit().putString("sort_order_$deviceId", order).apply()
    }
    fun getAlertSortOrder(deviceId: String): String {
        return alertFilterPrefs.getString("sort_order_$deviceId", "DESC") ?: "DESC"
    }

    fun saveAlertTypeFilter(deviceId: String, type: String) {
        alertFilterPrefs.edit().putString("type_filter_$deviceId", type).apply()
    }
    fun getAlertTypeFilter(deviceId: String): String {
        return alertFilterPrefs.getString("type_filter_$deviceId", "Semua Tipe") ?: "Semua Tipe"
    }

    fun saveAlertLevelFilter(deviceId: String, level: String) {
        alertFilterPrefs.edit().putString("level_filter_$deviceId", level).apply()
    }
    fun getAlertLevelFilter(deviceId: String): String {
        return alertFilterPrefs.getString("level_filter_$deviceId", "Semua Level") ?: "Semua Level"
    }

    fun saveAlertStatusFilter(deviceId: String, status: String) {
        alertFilterPrefs.edit().putString("status_filter_$deviceId", status).apply()
    }
    fun getAlertStatusFilter(deviceId: String): String {
        return alertFilterPrefs.getString("status_filter_$deviceId", "Semua Status") ?: "Semua Status"
    }


    fun loadAlertHistory(
        deviceId: String,
        alertType: String?,
        severity: String?,
        status: String?,
        timeRange: String?,
        startDate: String?,
        endDate: String?,
        sortOrder: String?
    ) {
        viewModelScope.launch {
            _isHistoryLoading.postValue(true)
            val token = getToken()
            if (token == null) {
                _historyError.postValue("Sesi tidak valid.")
                _isHistoryLoading.postValue(false)
                return@launch
            }

            try {
                if (isNetworkAvailable(getApplication())) {
                    _isHistoryOffline.postValue(false)
                    val response = ApiClient.apiService.getAlertHistory(
                        token = "Bearer $token",
                        deviceId = deviceId,
                        sortOrder = sortOrder,
                        alertType = alertType,
                        severity = severity,
                        isActive = if (status != null) status == "Aktif" else null,
                        timeRange = timeRange,
                        startDate = startDate,
                        endDate = endDate
                    )

                    if (response.isSuccessful) {
                        val alertsFromApi = response.body()?.data ?: emptyList()
                        _alertHistory.postValue(alertsFromApi)
                        withContext(Dispatchers.IO) {
                            val alertEntities = alertsFromApi.map { it.toEntity() }
                            alertHistoryDao.clearForDevice(deviceId)
                            alertHistoryDao.insertAll(alertEntities)
                        }
                    } else {
                        Log.e("SharedViewModel", "Gagal load riwayat dari API, coba dari cache. Kode: ${response.code()}")
                        loadAlertHistoryFromCache(deviceId)
                    }
                } else {
                    Log.d("SharedViewModel", "Tidak ada koneksi, ambil riwayat dari cache.")
                    _isHistoryOffline.postValue(true)
                    loadAlertHistoryFromCache(deviceId)
                }
            } catch (e: Exception) {
                Log.e("SharedViewModel", "Koneksi gagal, ambil riwayat dari cache.", e)
                _isHistoryOffline.postValue(true)
                loadAlertHistoryFromCache(deviceId)
            } finally {
                _isHistoryLoading.postValue(false)
            }
        }
    }

    private suspend fun loadAlertHistoryFromCache(deviceId: String) {
        val cachedAlerts = withContext(Dispatchers.IO) {
            alertHistoryDao.getAllForDevice(deviceId).map { it.toModel() }
        }
        _alertHistory.postValue(cachedAlerts)
        if (cachedAlerts.isEmpty()) {
            _historyError.postValue("Tidak ada data tersimpan dan koneksi internet gagal.")
        }
    }

    fun saveChartState(deviceId: String, matrix: Matrix, timestamp: String?, value: Float?) {
        val newMatrix = Matrix(matrix)
        ChartStateHolder.chartStates[deviceId] = DeviceChartState(
            zoomMatrix = newMatrix,
            highlightedTimestamp = timestamp,
            highlightedValue = value
        )
    }

    fun getChartState(deviceId: String): DeviceChartState? {
        return ChartStateHolder.chartStates[deviceId]
    }

    fun clearChartState(deviceId: String) {
        ChartStateHolder.chartStates.remove(deviceId)
    }

    fun setOfflineMode(isOffline: Boolean) {
        _isOfflineMode.postValue(isOffline)
    }

    fun setLoading(isLoading: Boolean) {
        _isLoading.postValue(isLoading)
    }

    fun setSelectedDeviceForHistory(deviceId: String) {
        if (deviceId != this.selectedHistoryDeviceId) {
            this.selectedHistoryDeviceId = deviceId
        }
    }

    suspend fun fetchHistoryForDevice(deviceId: String, isPullToRefresh: Boolean = false): List<SensorData>? {
        return withContext(Dispatchers.IO) {
            var success = false
            var data: List<SensorData>? = null
            if (isNetworkAvailable(getApplication())) {
                _isHistoryOffline.postValue(false)
                try {
                    val token = getToken() ?: throw IllegalStateException("Token tidak ditemukan")
                    val response = ApiClient.apiService.getDeviceHistory(
                        token = "Bearer $token",
                        deviceId = deviceId,
                        sortOrder = "DESC",
                        startDate = null,
                        endDate = null,
                        limit = 0,
                        timeRange = null
                    )
                    if (response.isSuccessful) {
                        val freshData = response.body() ?: emptyList()
                        saveHistoryToDb(deviceId, freshData)
                        if (isPullToRefresh) {
                            withContext(Dispatchers.Main) {
                                _historyRefreshSuccess.postValue(true)
                            }
                        }
                        data = freshData
                        success = true
                    }
                } catch (e: Exception) {
                    Log.e("SharedViewModel", "Gagal fetch riwayat: ${e.message}")
                }
            }

            if (!success) {
                _isHistoryOffline.postValue(true)
                if (isPullToRefresh) {
                    withContext(Dispatchers.Main) {
                        _historyRefreshFailure.postValue(true)
                    }
                }
                data = loadHistoryFromDb(deviceId)
            }
            data
        }
    }

    fun filterLocalDataByTimeRange(localData: List<SensorData>, timeRange: String?, startDateStr: String?, endDateStr: String?): List<SensorData> {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val timestampParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val startTimestamp = startDateStr?.let { sdf.parse(it)?.time }
        val endTimestamp = endDateStr?.let { sdf.parse(it)?.time }
        if (startTimestamp != null && endTimestamp != null) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply { timeInMillis = endTimestamp }
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val filterEndDate = cal.timeInMillis
            return localData.filter { data ->
                try {
                    val itemTimestamp = timestampParser.parse(data.timestamp)?.time ?: 0
                    itemTimestamp >= startTimestamp && itemTimestamp < filterEndDate
                } catch (e: Exception) {
                    false
                }
            }
        }
        else if (timeRange != null && timeRange != "all") {
            val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
            val filterStartDate = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
            when (timeRange) {
                "7d" -> filterStartDate.add(Calendar.DAY_OF_YEAR, -7)
                "30d" -> filterStartDate.add(Calendar.DAY_OF_YEAR, -30)
                "90d" -> filterStartDate.add(Calendar.DAY_OF_YEAR, -90)
            }
            return localData.filter { data ->
                try {
                    val itemTimestamp = timestampParser.parse(data.timestamp)?.time ?: 0
                    itemTimestamp >= filterStartDate.timeInMillis && itemTimestamp <= now.timeInMillis
                } catch (e: Exception) {
                    false
                }
            }
        }
        else {
            return localData
        }
    }

    fun loadInitialDataIfNeeded() {
        if (_devices.value == null) {
            getToken()?.let { token ->
                fetchInitialData(token, forceRefresh = true)
            }
        }
    }

    fun fetchInitialData(token: String, forceRefresh: Boolean = false, isPullToRefresh: Boolean = false) {
        if (_devices.value != null && !forceRefresh) {
            return
        }
        viewModelScope.launch {
            _isLoading.postValue(true)
            var isSuccessOnline = false
            if (isNetworkAvailable(getApplication())) {
                _isOfflineMode.postValue(false)
                try {
                    val baseDevicesResponse = ApiClient.apiService.getAllDevices("Bearer $token")
                    if (baseDevicesResponse.isSuccessful) {
                        val devicesFromApi = baseDevicesResponse.body() ?: emptyList()
                        val completeDeviceList = fetchDeviceDetails(token, devicesFromApi)
                        val correctedList = completeDeviceList.map { device ->
                            if (device.name.isNullOrBlank()) device.copy(name = device.device_id) else device
                        }
                        _devices.postValue(correctedList)
                        saveDataToCache(correctedList)
                        fetchAllHistoriesAndCacheThem(token, correctedList)
                        if (isPullToRefresh) {
                            _pullToRefreshSuccess.postValue(true)
                        }
                        isSuccessOnline = true

                        // PANGGIL FUNGSI SINKRONISASI SETELAH DATA PERANGKAT BERHASIL DIMUAT
                        subscribeToAllDeviceNotifications()

                    }
                } catch (e: Exception) {
                    Log.e("SharedViewModel", "Gagal fetch online: ${e.message}")
                }
            }
            if (!isSuccessOnline) {
                if (isPullToRefresh) {
                    _pullToRefreshFailure.postValue(true)
                }
                val cachedDevices = loadDevicesFromDb()
                _devices.postValue(cachedDevices)
                _isOfflineMode.postValue(true)
            }
            _isLoading.postValue(false)
        }
    }

    suspend fun getHistoryForExport(deviceId: String, timeRange: String?, startDate: String?, endDate: String?): List<SensorData> {
        return withContext(Dispatchers.IO) {
            val cached = loadHistoryFromDb(deviceId)
            filterLocalDataByTimeRange(cached, timeRange, startDate, endDate)
        }
    }

    private suspend fun loadHistoryFromDb(deviceId: String): List<SensorData> {
        return sensorDataDao.getAllByDevice(deviceId).map { it.toModel() }
    }

    private suspend fun saveHistoryToDb(deviceId: String, data: List<SensorData>) {
        val entities = data.map {
            SensorDataEntity(
                device_id = it.device_id, timestamp = it.timestamp, water_level_cm = it.water_level_cm,
                temperature_c = it.temperature_c, turbidity_ntu = it.turbidity_ntu,
                tds_ppm = it.tds_ppm, rainfall_value_raw = it.rainfall_value_raw
            )
        }
        sensorDataDao.clearForDevice(deviceId)
        sensorDataDao.insertAll(entities)
    }

    private suspend fun loadDevicesFromDb(): List<Device> {
        return withContext(Dispatchers.IO) {
            deviceDao.getAllDevices().map { entity ->
                val latestReadingFromDb = sensorDataDao.getLatestByDevice(entity.device_id)
                val alertCountFromDb = floodAlertDao.getAlertCountForDevice(entity.device_id)
                entity.toModel().copy(
                    latest_reading = latestReadingFromDb?.toModel(),
                    alert_count = alertCountFromDb
                )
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

    private suspend fun fetchDeviceDetails(token: String, deviceList: List<Device>): List<Device> {
        return withContext(Dispatchers.IO) {
            deviceList.map { device ->
                try {
                    val alertCountDeferred = async {
                        val historyResponse = ApiClient.apiService.getDeviceHistory("Bearer $token", device.device_id, sortOrder = "DESC", limit = 0)
                        if (historyResponse.isSuccessful) calculateAlertsFromHistory(device, historyResponse.body() ?: emptyList()) else 0
                    }
                    val latestReadingDeferred = async {
                        val readingResponse = ApiClient.apiService.getLatestReading("Bearer $token", device.device_id)
                        if (readingResponse.isSuccessful) readingResponse.body() else null
                    }
                    device.copy(alert_count = alertCountDeferred.await(), latest_reading = latestReadingDeferred.await())
                } catch (e: Exception) {
                    Log.e("SharedViewModel", "Gagal mengambil detail untuk ${device.device_id}", e)
                    device
                }
            }
        }
    }

    private suspend fun calculateAlertsFromHistory(device: Device, history: List<SensorData>): Int {
        var alertCount = 0
        var wasInAlertState = false
        val threshold = device.alert_threshold_absolute_cm ?: (device.sensor_height_cm?.let { it * (device.alert_threshold_percentage ?: 0.8f) })
        if (threshold == null) return 0
        val newAlertsToCache = mutableListOf<FloodAlertEntity>()
        val sortedHistory = history.sortedBy { it.timestamp }
        for (data in sortedHistory) {
            val waterLevel = data.water_level_cm ?: continue
            val isInAlertStateNow = waterLevel >= threshold
            if (isInAlertStateNow && !wasInAlertState) {
                alertCount++
                newAlertsToCache.add(FloodAlertEntity(deviceId = data.device_id, serverTimestamp = data.timestamp, waterLevel_cm = waterLevel))
            }
            wasInAlertState = isInAlertStateNow
        }
        withContext(Dispatchers.IO) {
            floodAlertDao.clearForDevice(device.device_id)
            floodAlertDao.insertAll(newAlertsToCache)
        }
        return alertCount
    }

    private suspend fun saveDataToCache(devicesFromApi: List<Device>) {
        withContext(Dispatchers.IO) {
            val deviceEntities = devicesFromApi.map { device ->
                DeviceEntity(
                    device_id = device.device_id, name = device.name, latitude = device.latitude,
                    longitude = device.longitude, location = device.location
                )
            }
            deviceDao.clearALL()
            deviceDao.insertALL(deviceEntities)
        }
    }

    private fun fetchAllHistoriesAndCacheThem(token: String, devices: List<Device>) {
        if (devices.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            devices.forEach { device ->
                try {
                    val response = ApiClient.apiService.getDeviceHistory("Bearer $token", device.device_id, sortOrder = "DESC", limit = 0)
                    if (response.isSuccessful) {
                        val historyData = response.body() ?: emptyList()
                        if (historyData.isNotEmpty()) {
                            saveHistoryToDb(device.device_id, historyData)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("SharedViewModel", "Error saat caching riwayat untuk ${device.device_id}", e)
                }
            }
        }
    }

    private fun getToken(): String? {
        val sharedPrefs = getApplication<Application>().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        return sharedPrefs.getString("jwt_token", null)
    }

    fun onPullToRefreshSuccessShown() {
        _pullToRefreshSuccess.value = null
    }

    fun onPullToRefreshFailureShown() {
        _pullToRefreshFailure.value = null
    }

    fun onHistoryRefreshSuccessShown() {
        _historyRefreshSuccess.value = null
    }
}