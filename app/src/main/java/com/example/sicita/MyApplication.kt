package com.example.sicita

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.example.sicita.data.network.ApiClient
import com.example.sicita.ui.NotificationUtils

class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Panggil inisialisasi ApiClient di sini. Ini sangat penting!
        ApiClient.initialize(this)

        // Baris untuk membuat channel notifikasi saat aplikasi pertama kali dijalankan.
        NotificationUtils.createNotificationChannels(this)

        // Kode Anda yang sudah ada untuk tema tetap dipertahankan
        val sharedPref = getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val theme = sharedPref.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(theme)
    }
}