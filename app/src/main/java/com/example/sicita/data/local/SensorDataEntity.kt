package com.example.sicita.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sensor_data")
data class SensorDataEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val device_id: String,
    val timestamp: String,
    val water_level_cm: Float?,
    val temperature_c: Float?,
    val turbidity_ntu: Float?,
    val tds_ppm: Float?,
    val rainfall_value_raw: Int?
)
