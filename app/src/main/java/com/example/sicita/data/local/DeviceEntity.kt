package com.example.sicita.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "device")
data class DeviceEntity(
    @PrimaryKey val device_id: String,
    val name: String?,
    val latitude: Double?,
    val longitude: Double?,
    val location: String?
)
