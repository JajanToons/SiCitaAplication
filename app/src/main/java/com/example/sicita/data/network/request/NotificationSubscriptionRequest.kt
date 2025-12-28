package com.example.sicita.data.network.request

import com.google.gson.annotations.SerializedName

data class NotificationSubscriptionRequest(
    // Menggunakan "fcmToken" agar sesuai dengan logika backend yang baru
    @SerializedName("fcmToken")
    val fcmToken: String,

    // Dibuat nullable (?) dan diberi nilai default null
    // Ini penting agar saat mendaftar token pertama kali (subscribe),
    // field ini tidak perlu dikirim.
    @SerializedName("deviceIds")
    val deviceIds: List<String>? = null
)