package com.example.sicita.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.sicita.data.local.AppDatabase
import com.example.sicita.data.local.UserEntity
import com.example.sicita.data.local.toModel
import com.example.sicita.data.models.User
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.CreateUserRequest
import com.example.sicita.data.network.request.UpdateUserRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UserManagementViewModel(application: Application) : AndroidViewModel(application) {

    private val userDao = AppDatabase.getDatabase(application).userDao()

    private val _adminUsers = MutableLiveData<List<User>>()
    val adminUsers: LiveData<List<User>> = _adminUsers

    private val _activeUsers = MutableLiveData<List<User>>()
    val activeUsers: LiveData<List<User>> = _activeUsers

    private val _pendingUsers = MutableLiveData<List<User>>()
    val pendingUsers: LiveData<List<User>> = _pendingUsers

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _pullToRefreshSuccess = MutableLiveData<Boolean?>()
    val pullToRefreshSuccess: LiveData<Boolean?> = _pullToRefreshSuccess

    // [BARU] LiveData untuk menandakan kegagalan refresh
    private val _pullToRefreshFailure = MutableLiveData<Boolean?>()
    val pullToRefreshFailure: LiveData<Boolean?> = _pullToRefreshFailure

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _toastMessage = MutableLiveData<String?>()
    val toastMessage: LiveData<String?> = _toastMessage

    private val _updateResult = MutableLiveData<Result<User>>()
    val updateResult: LiveData<Result<User>> = _updateResult

    fun loadUsers(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoading.postValue(true)
            var successOnline = false

            if (isNetworkAvailable(getApplication())) {
                try {
                    val token = getToken() ?: throw IllegalStateException("Token tidak valid")
                    val response = ApiClient.apiService.adminGetAllUsers("Bearer $token", null, null)

                    if (response.isSuccessful) {
                        val allUsers = response.body() ?: emptyList()
                        saveUsersToCache(allUsers)
                        processAndPostUsers(allUsers)
                        if (isRefresh) {
                            _pullToRefreshSuccess.postValue(true)
                        }
                        successOnline = true
                    }
                } catch (e: Exception) {
                    // Terjadi error saat mencoba koneksi ke API
                }
            }

            // [PERUBAHAN] Logika fallback dan notifikasi gagal refresh
            if (!successOnline) {
                // Jika gagal online, muat dari cache
                loadUsersFromCache()
                if (isRefresh) {
                    // Kirim sinyal kegagalan jika ini adalah aksi refresh
                    _pullToRefreshFailure.postValue(true)
                }
            }

            _isLoading.postValue(false)
        }
    }

    private fun loadUsersFromCache() {
        viewModelScope.launch {
            val cachedEntities = withContext(Dispatchers.IO) { userDao.getAllUsers() }
            processAndPostUsers(cachedEntities.map { it.toModel() })
        }
    }

    private suspend fun saveUsersToCache(users: List<User>) {
        withContext(Dispatchers.IO) {
            val entities = users.map { UserEntity(it.id, it.username, it.email, it.role, it.is_active) }
            userDao.clearAll()
            userDao.insertAll(entities)
        }
    }

    private fun processAndPostUsers(users: List<User>) {
        _pendingUsers.postValue(users.filter { !it.is_active }.sortedBy { it.id })
        _adminUsers.postValue(users.filter { it.is_active && it.role == "admin" }.sortedBy { it.id })
        _activeUsers.postValue(users.filter { it.is_active && it.role == "user" }.sortedBy { it.id })
    }

    fun approveUser(user: User) {
        performApiAction(
            onSuccessMessage = "Pengguna ${user.username} berhasil disetujui.",
            onErrorMessage = "Gagal menyetujui pengguna.",
            apiCall = { token -> ApiClient.apiService.adminApproveUser("Bearer $token", user.id) }
        )
    }

    fun deleteUser(user: User) {
        performApiAction(
            onSuccessMessage = "Pengguna ${user.username} berhasil dihapus.",
            onErrorMessage = "Gagal menghapus pengguna.",
            apiCall = { token -> ApiClient.apiService.adminDeleteUser("Bearer $token", user.id) }
        )
    }

    private fun <T> performApiAction(onSuccessMessage: String, onErrorMessage: String, apiCall: suspend (String) -> retrofit2.Response<T>) {
        viewModelScope.launch {
            if (!isNetworkAvailable(getApplication())) {
                _toastMessage.postValue("Tidak ada koneksi internet.")
                return@launch
            }

            _isLoading.postValue(true)
            try {
                val token = getToken() ?: return@launch
                val response = apiCall(token)
                if (response.isSuccessful) {
                    _toastMessage.postValue(onSuccessMessage)
                    loadUsers(isRefresh = false)
                } else {
                    _toastMessage.postValue(onErrorMessage)
                    _isLoading.postValue(false)
                }
            } catch (e: Exception) {
                _error.postValue("Error: ${e.message}")
                _isLoading.postValue(false)
            }
        }
    }

    fun createUser(token: String, request: CreateUserRequest) {
        viewModelScope.launch {
            _isLoading.postValue(true)
            try {
                val response = ApiClient.apiService.adminCreateUser("Bearer $token", request)
                if (response.isSuccessful) {
                    _toastMessage.value = "Pengguna ${request.username} berhasil dibuat."
                    loadUsers(isRefresh = false)
                } else {
                    _error.value = "Gagal membuat pengguna: ${response.errorBody()?.string()}"
                    _isLoading.postValue(false)
                }
            } catch (e: Exception) {
                _error.value = "Error: ${e.message}"
                _isLoading.postValue(false)
            }
        }
    }

    fun updateUser(token: String, userId: Int, request: UpdateUserRequest) {
        viewModelScope.launch {
            _isLoading.postValue(true)
            try {
                val response = ApiClient.apiService.adminUpdateUser("Bearer $token", userId, request)
                if (response.isSuccessful && response.body() != null) {
                    _updateResult.value = Result.success(response.body()!!)
                    _toastMessage.value = "Pengguna berhasil diperbarui."
                    loadUsers(isRefresh = false)
                } else {
                    val errorMsg = response.errorBody()?.string() ?: "Terjadi kesalahan."
                    _updateResult.value = Result.failure(Exception(errorMsg))
                    _isLoading.postValue(false)
                }
            } catch (e: Exception) {
                _updateResult.value = Result.failure(e)
                _isLoading.postValue(false)
            }
        }
    }

    private fun getToken(): String? {
        val sharedPref = getApplication<Application>().getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("jwt_token", null)
    }

    fun onToastMessageShown() { _toastMessage.value = null }
    fun onPullToRefreshSuccessShown() { _pullToRefreshSuccess.value = null }

    // [BARU] Fungsi untuk mereset status gagal refresh
    fun onPullToRefreshFailureShown() { _pullToRefreshFailure.value = null }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}