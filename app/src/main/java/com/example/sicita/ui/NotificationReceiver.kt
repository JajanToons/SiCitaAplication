package com.example.sicita.ui

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.sicita.R

class NotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // ▼▼▼ KODE PERBAIKAN DIMULAI DARI SINI ▼▼▼
        val settingsPref = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val areNotificationsEnabled = settingsPref.getBoolean("notifications_enabled", false)

        if (!areNotificationsEnabled) {
            Log.d("NotificationReceiver", "Broadcast diterima, tapi notifikasi diblokir oleh preferensi pengguna.")
            return // Hentikan eksekusi jika notifikasi dinonaktifkan
        }
        // ▲▲▲ AKHIR KODE PERBAIKAN ▲▲▲

        Log.d("NotificationReceiver", "Menerima broadcast untuk menampilkan notifikasi banjir.")

        // Ekstrak data yang mungkin dikirim bersama intent
        // Jika tidak ada, gunakan nilai default
        val deviceName = intent.getStringExtra("DEVICE_NAME") ?: "Perangkat"
        val waterLevel = intent.getFloatExtra("WATER_LEVEL", 0.0f)
        val formattedWaterLevel = String.format("%.1f", waterLevel)

        // PENTING: Mulai service suara dari sini juga sebagai jaring pengaman
        val serviceIntent = Intent(context, AlarmSoundService::class.java).apply {
            action = AlarmSoundService.ACTION_PLAY
        }
        context.startService(serviceIntent)

        // --- BUAT NOTIFIKASI YANG BENAR DARI SINI ---
        val notificationManager = NotificationManagerCompat.from(context)
        val notificationId = deviceName.hashCode()

        // Intent untuk membuka aplikasi
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent: PendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Intent untuk menghentikan suara (menggunakan AlarmStopReceiver)
        val stopSoundIntent = Intent(context, AlarmStopReceiver::class.java).apply {
            data = Uri.parse("sicita://stop/$notificationId")
        }
        val stopSoundPendingIntent: PendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            stopSoundIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Bangun notifikasi LENGKAP dengan tombol HENTIKAN
        val notification = NotificationCompat.Builder(context, NotificationUtils.FLOOD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("🚨 PERINGATAN BANJIR 🚨")
            .setContentText("Air $formattedWaterLevel cm di $deviceName.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent)
            .setDeleteIntent(stopSoundPendingIntent) // Untuk swipe
            .setAutoCancel(true)
            .addAction(R.drawable.ic_clear, "HENTIKAN", stopSoundPendingIntent) // Untuk tombol
            .build()

        // Tampilkan notifikasi yang sudah benar
        notificationManager.notify(notificationId, notification)
    }
}