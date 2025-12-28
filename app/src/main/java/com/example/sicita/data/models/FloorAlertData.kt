package com.example.sicita.data.models

data class FloodAlertData(
    val deviceId: String?,
    val message: String?,
    val title: String?,
    val waterLevel_cm: Float?,
    val serverTimestamp: String?
)