// Lokasi: app/src/main/java/com/example/sicita/data/local/AlertHistoryEntity.kt
package com.example.sicita.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.sicita.data.models.Alert

/**
 * Mendefinisikan skema tabel 'alert_history' di database Room.
 * Setiap properti di kelas ini akan menjadi kolom di tabel.
 */
@Entity(tableName = "alert_history")
data class AlertHistoryEntity(
    @PrimaryKey val id: Int,
    val deviceId: String,
    val alertType: String,
    val message: String,
    val severity: String,
    val isActive: Boolean,
    val triggeredAt: String,
    val resolvedAt: String?
)

/**
 * Fungsi ekstensi untuk mengubah objek Entity (dari database) menjadi objek Model (untuk UI).
 */
fun AlertHistoryEntity.toModel(): Alert {
    return Alert(
        id = this.id,
        deviceId = this.deviceId,
        alertType = this.alertType,
        message = this.message,
        severity = this.severity,
        isActive = this.isActive,
        triggeredAt = this.triggeredAt,
        resolvedAt = this.resolvedAt
    )
}

/**
 * Fungsi ekstensi untuk mengubah objek Model (dari API) menjadi objek Entity (untuk disimpan ke database).
 */
fun Alert.toEntity(): AlertHistoryEntity {
    return AlertHistoryEntity(
        id = this.id,
        deviceId = this.deviceId,
        alertType = this.alertType,
        message = this.message,
        severity = this.severity,
        isActive = this.isActive,
        triggeredAt = this.triggeredAt,
        resolvedAt = this.resolvedAt
    )
}