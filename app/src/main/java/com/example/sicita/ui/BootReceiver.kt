package com.example.sicita.ui // Pastikan package-nya benar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Pastikan event yang diterima adalah BOOT_COMPLETED
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "HP Selesai Boot, memulai service...")
            val serviceIntent = Intent(context, FloodNotificationService::class.java)

            // Gunakan startForegroundService untuk Android Oreo (API 26) ke atas
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }
    }
}