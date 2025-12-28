package com.example.sicita.data.network.request

import com.google.gson.annotations.SerializedName

/**
 * Data class ini merepresentasikan struktur JSON yang dikirim ke backend
 * saat membuat atau memperbarui perangkat. Nama field menggunakan @SerializedName
 * agar cocok dengan yang diharapkan oleh backend (snake_case).
 */
data class DeviceRequest(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("name")
    val name: String,

    @SerializedName("location")
    val location: String?,

    @SerializedName("description")
    val description: String?,

    @SerializedName("sensor_height_cm")
    val sensorHeight: Float?,

    @SerializedName("latitude")
    val latitude: Double?,

    @SerializedName("longitude")
    val longitude: Double?,

    @SerializedName("alert_threshold_percentage")
    val alertThresholdPercentage: Float?,

    @SerializedName("alert_threshold_absolute_cm")
    val alertThresholdAbsolute: Float?
)