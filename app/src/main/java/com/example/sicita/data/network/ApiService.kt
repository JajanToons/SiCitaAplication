package com.example.sicita.data.network

import com.example.sicita.data.models.Alert
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.SensorData
import com.example.sicita.data.models.User
import com.example.sicita.data.network.request.*
import com.example.sicita.data.network.response.*
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.*

/**
 * Kelas data untuk membungkus respons JSON dari API alert.
 * Backend mengembalikan objek yang berisi list dari Alert di dalam field "data".
 */
data class AlertApiResponse(
    @SerializedName("data")
    val data: List<Alert>
)

interface ApiService {

    // --- Endpoint untuk Otentikasi (Auth) ---
    @POST("api/auth/login")
    suspend fun loginUser(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/auth/register")
    suspend fun registerUser(@Body request: RegisterRequest): Response<RegisterResponse>

    @POST("api/auth/mobile-oauth-login")
    suspend fun loginWithGoogle(@Body request: GoogleLoginRequest): Response<LoginResponse>

    @POST("api/auth/request-password-reset")
    suspend fun requestPasswordReset(@Body request: ForgotPasswordRequest): Response<GenericApiResponse>

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<GenericApiResponse>

    // --- Endpoint untuk User ---
    @PATCH("api/users/me/profile")
    suspend fun updateUserProfile(
        @Header("Authorization") token: String,
        @Body request: UpdateProfileRequest
    ): Response<User>

    @POST("api/users/me/change-password")
    suspend fun changePassword(
        @Header("Authorization") token: String,
        @Body request: ChangePasswordRequest
    ): Response<GenericApiResponse>

    // --- Endpoint untuk Device & Sensor Data ---
    @Headers("Cache-Control: no-cache")
    @GET("api/devices")
    suspend fun getAllDevices(@Header("Authorization") token: String): Response<List<Device>>

    @POST("api/devices")
    suspend fun createDevice(
        @Header("Authorization") token: String,
        @Body deviceData: DeviceRequest
    ): Response<Device>

    @PATCH("api/devices/{deviceId}")
    suspend fun updateDevice(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String,
        @Body deviceData: DeviceRequest
    ): Response<Device>

    @DELETE("api/devices/{deviceId}")
    suspend fun deleteDevice(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String
    ): Response<Unit>

    @POST("api/devices/{deviceId}/api-key")
    suspend fun generateApiKey(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String
    ): Response<ApiKeyResponse>

    @Headers("Cache-Control: no-cache")
    @GET("api/devices/{deviceId}/latest-reading")
    suspend fun getLatestReading(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String
    ): Response<SensorData>

    @Headers("Cache-Control: no-cache")
    @GET("api/sensor-data/history/{deviceId}")
    suspend fun getDeviceHistory(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String,
        @Query("sortOrder") sortOrder: String = "DESC",
        @Query("limit") limit: Int = 0,
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null,
        @Query("timeRange") timeRange: String? = null
    ): Response<List<SensorData>>

    // --- Endpoint untuk Alert History ---
    @Headers("Cache-Control: no-cache")
    @GET("api/alerts/{deviceId}")
    suspend fun getAlertHistory(
        @Header("Authorization") token: String,
        @Path("deviceId") deviceId: String,
        @Query("limit") limit: Int = 100,
        @Query("sortOrder") sortOrder: String?,
        @Query("alertType") alertType: String? = null,
        @Query("severity") severity: String? = null,
        @Query("isActive") isActive: Boolean? = null,
        @Query("timeRange") timeRange: String? = null,
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null
    ): Response<AlertApiResponse>

    // --- Endpoint untuk Manajemen User (Admin) ---
    @Headers("Cache-control: no-cache")
    @GET("api/users")
    suspend fun adminGetAllUsers(
        @Header("Authorization") token: String,
        @Query("is_active") isActive: Boolean?,
        @Query("role") role: String?
    ): Response<List<User>>

    @POST("api/users/admin-create")
    suspend fun adminCreateUser(
        @Header("Authorization") token: String,
        @Body createUserRequest: CreateUserRequest
    ): Response<User>

    @PATCH("api/users/{userId}/approve")
    suspend fun adminApproveUser(
        @Header("Authorization") token: String,
        @Path("userId") userId: Int
    ): Response<User>

    @DELETE("api/users/{userId}")
    suspend fun adminDeleteUser(
        @Header("Authorization") token: String,
        @Path("userId") userId: Int
    ): Response<Unit>

    @PATCH("api/users/{id}")
    suspend fun adminUpdateUser(
        @Header("Authorization") token: String,
        @Path("id") userId: Int,
        @Body request: UpdateUserRequest
    ): Response<User>

    // --- Endpoint untuk Notifikasi ---

    /**
     * Mengirim token FCM dari perangkat mobile ke backend untuk didaftarkan.
     * Menggunakan endpoint publik /api/subscribe.
     */
    @POST("api/subscribe")
    suspend fun subscribeMobileDevice(
        @Body request: NotificationSubscriptionRequest
    ): Response<GenericApiResponse>

    /**
     * Setelah perangkat terdaftar, fungsi ini mengatur perangkat mana saja
     * yang notifikasinya ingin diterima oleh token ini.
     * Menggunakan endpoint terproteksi /api/notification-preferences.
     */
    @POST("api/notification-preferences")
    suspend fun updateNotificationPreferences(
        @Header("Authorization") token: String,
        @Body request: NotificationSubscriptionRequest
    ): Response<GenericApiResponse>
}