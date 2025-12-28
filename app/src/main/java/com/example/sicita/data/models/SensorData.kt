package com.example.sicita.data.models

import android.os.Parcelable
import com.example.sicita.data.local.SensorDataEntity
import kotlinx.parcelize.Parcelize

// Menambahkan anotasi @Parcelize dan implementasi Parcelable
@Parcelize
data class SensorData(
    val device_id: String,
    val timestamp: String,
    val water_level_cm: Float?,
    val temperature_c: Float?,
    val tds_ppm: Float?,
    val turbidity_ntu: Float?,
    val rainfall_value_raw: Int?
) : Parcelable