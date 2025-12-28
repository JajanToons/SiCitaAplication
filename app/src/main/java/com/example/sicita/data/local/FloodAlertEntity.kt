package com.example.sicita.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "flood_alerts")
data class FloodAlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val deviceId: String,
    val serverTimestamp: String,
    val waterLevel_cm: Float
)