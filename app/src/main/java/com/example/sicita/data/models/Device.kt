package com.example.sicita.data.models

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

@Parcelize
data class Device(
    @SerializedName("device_id")
    val device_id: String,

    @SerializedName("name")
    val name: String?,

    @SerializedName("location")
    val location: String?,

    @SerializedName("description")
    val description: String?,

    @SerializedName("sensor_height_cm")
    val sensor_height_cm: Float?,

    // Properti ini sebaiknya dihitung di UI, bukan dari API
    // jadi bisa dihapus jika tidak digunakan secara aktif dari response API
    @SerializedName("is_offline")
    var is_offline: Boolean?,

    @SerializedName("last_seen_at")
    val last_seen_at: String?,

    @SerializedName("latitude")
    val latitude: Double?,

    @SerializedName("longitude")
    val longitude: Double?,

    @SerializedName("latest_reading")
    var latest_reading: SensorData?,

    @SerializedName("alert_threshold_percentage")
    val alert_threshold_percentage: Float?,

    @SerializedName("alert_threshold_absolute_cm")
    val alert_threshold_absolute_cm: Float?,

    @SerializedName("api_key_hash")
    val api_key_hash: String?,

    // Diubah untuk konsistensi nama variabel (camelCase)
    @SerializedName("updated_at")
    val updatedAt: String?,

    // --- TAMBAHAN BARU ---
    // Properti ini khusus untuk menyimpan waktu generate API Key dari backend
    @SerializedName("api_key_updated_at")
    val apiKeyUpdatedAt: String?,

    @SerializedName("alert_count")
    var alert_count: Int = 0
) : Parcelable