package com.example.sicita.data.models

import com.example.sicita.data.local.DeviceEntity
import com.example.sicita.data.local.SensorDataEntity
import com.example.sicita.data.local.UserEntity

// --- Device Mappers ---

/**
 * Mengubah objek Device (dari API/UI) menjadi objek DeviceEntity (untuk database).
 * Hanya menyimpan field yang relevan untuk penyimpanan lokal.
 */
fun Device.toEntity(): DeviceEntity {
    return DeviceEntity(
        device_id = device_id,
        name = name,
        latitude = latitude,
        longitude = longitude,
        location = location
    )
}

/**
 * Mengubah objek DeviceEntity (dari database) menjadi objek Device (untuk UI).
 * Memberi nilai default untuk properti yang tidak disimpan di database.
 * Ini berguna saat menampilkan data dari cache lokal (misalnya saat offline).
 */
fun DeviceEntity.toModel(): Device {
    return Device(
        device_id = this.device_id,
        name = this.name,
        location = this.location,
        latitude = this.latitude,
        longitude = this.longitude,
        // Properti di bawah ini tidak ada di database, jadi diberi nilai default
        description = null,
        sensor_height_cm = null,
        is_offline = true, // Diasumsikan offline jika data diambil dari DB
        last_seen_at = null,
        latest_reading = null,
        alert_threshold_percentage = null,
        alert_threshold_absolute_cm = null,
        api_key_hash = null,
        updatedAt = null,
        apiKeyUpdatedAt = null,
        alert_count = 0
    )
}


// --- SensorData Mappers ---

/**
 * Mengubah objek SensorData (dari API/UI) menjadi objek SensorDataEntity (untuk database).
 */
fun SensorData.toEntity(): SensorDataEntity {
    return SensorDataEntity(
        device_id = device_id,
        timestamp = timestamp,
        water_level_cm = water_level_cm,
        temperature_c = temperature_c,
        tds_ppm = tds_ppm,
        turbidity_ntu = turbidity_ntu,
        rainfall_value_raw = rainfall_value_raw
    )
}

/**
 * Mengubah objek SensorDataEntity (dari database) menjadi objek SensorData (untuk UI).
 */
fun SensorDataEntity.toModel(): SensorData {
    return SensorData(
        device_id = device_id,
        timestamp = timestamp,
        water_level_cm = water_level_cm,
        temperature_c = temperature_c,
        tds_ppm = tds_ppm,
        turbidity_ntu = turbidity_ntu,
        rainfall_value_raw = rainfall_value_raw
    )
}


// --- User Mappers ---

/**
 * Mengubah objek UserEntity (dari database) menjadi objek User (untuk UI).
 */
fun UserEntity.toModel(): User {
    return User(
        id = this.id,
        username = this.username,
        email = this.email,
        role = this.role,
        is_active = this.is_active
    )
}

// Anda mungkin juga perlu mapper sebaliknya jika ada fitur edit user
// fun User.toEntity(): UserEntity { ... }