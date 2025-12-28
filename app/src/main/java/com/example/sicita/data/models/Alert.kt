// Lokasi: app/src/main/java/com/example/sicita/data/models/Alert.kt
package com.example.sicita.data.models

import com.google.gson.annotations.SerializedName

/**
 * Merepresentasikan satu item riwayat alert yang diterima dari API.
 * Anotasi @SerializedName digunakan untuk memetakan nama field JSON dari backend
 * ke properti di kelas data ini.
 */
data class Alert(
    @SerializedName("id")
    val id: Int,

    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("alert_type")
    val alertType: String,

    @SerializedName("severity")
    val severity: String,

    @SerializedName("message")
    val message: String,

    @SerializedName("is_active")
    val isActive: Boolean,

    @SerializedName("alert_triggered_at")
    val triggeredAt: String,

    @SerializedName("resolved_at")
    val resolvedAt: String?
)