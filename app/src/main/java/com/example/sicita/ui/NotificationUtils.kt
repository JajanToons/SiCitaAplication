package com.example.sicita.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.sicita.R

object NotificationUtils {

    const val FLOOD_CHANNEL_ID = "FloodWarningChannel_v3"
    const val SECONDARY_ALERT_CHANNEL_ID = "SecondaryAlertChannel_v1"
    const val SERVICE_CHANNEL_ID = "ServiceControlChannel_v2"
    const val TEST_CHANNEL_ID = "TestChannel_v2"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val floodChannel = NotificationChannel(
                FLOOD_CHANNEL_ID,
                "Peringatan Banjir Kritis",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Channel prioritas tertinggi untuk peringatan dini banjir."
                setSound(null, null) // Suara ditangani oleh service
                enableLights(true)
                lightColor = Color.RED
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 500, 1000)
                setBypassDnd(true)
            }

            val secondaryAlertChannel = NotificationChannel(
                SECONDARY_ALERT_CHANNEL_ID,
                "Peringatan Lainnya",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Channel untuk peringatan non-darurat."
                // Tidak ada setSound(), agar menggunakan suara notifikasi default sistem.
                enableVibration(true)
            }

            val testChannel = NotificationChannel(
                TEST_CHANNEL_ID,
                "Notifikasi Tes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Channel untuk notifikasi tes dari aplikasi"
                setSound(null, null)
            }

            notificationManager.createNotificationChannel(floodChannel)
            notificationManager.createNotificationChannel(secondaryAlertChannel)
            notificationManager.createNotificationChannel(testChannel)
        }
    }

    fun sendSecondaryAlertNotification(context: Context, deviceName: String, alertType: String, message: String) {
        val settingsPref = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val areSecondaryNotificationsEnabled = settingsPref.getBoolean("secondary_notifications_enabled", true)

        if (!areSecondaryNotificationsEnabled) {
            Log.d("NotificationUtils", "Notifikasi sekunder diblokir oleh preferensi pengguna.")
            return
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = (deviceName + message + System.currentTimeMillis()).hashCode()

        val title = when (alertType) {
            "rapid_rise" -> "⚠️ Peringatan Kenaikan Cepat"
            "critical_water_quality" -> "💧 Peringatan Kualitas Air"
            "device_status" -> "ℹ️ Info Status Perangkat"
            else -> "Peringatan Perangkat"
        }
        val contentText = "$deviceName: $message"

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent: PendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, SECONDARY_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    fun sendFloodNotification(context: Context, deviceName: String, waterLevel: Float) {
        val settingsPref = context.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val areNotificationsEnabled = settingsPref.getBoolean("notifications_enabled", false)

        if (!areNotificationsEnabled) {
            Log.d("NotificationUtils", "Notifikasi banjir diblokir oleh preferensi pengguna.")
            return
        }

        val serviceIntent = Intent(context, AlarmSoundService::class.java).apply {
            action = AlarmSoundService.ACTION_PLAY
        }
        context.startService(serviceIntent)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = deviceName.hashCode()
        val formattedWaterLevel = String.format("%.1f", waterLevel)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val openAppPendingIntent: PendingIntent = PendingIntent.getActivity(context, notificationId, openAppIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val stopSoundIntent = Intent(context, AlarmStopReceiver::class.java).apply {
            data = Uri.parse("sicita://stop/$notificationId")
        }
        val stopSoundPendingIntent: PendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            stopSoundIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, FLOOD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("🚨 PERINGATAN BANJIR 🚨")
            .setContentText("Air $formattedWaterLevel cm di $deviceName.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openAppPendingIntent)
            .setDeleteIntent(stopSoundPendingIntent)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_clear, "HENTIKAN", stopSoundPendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    fun sendTestNotificationWithLoopingSound(context: Context) {
        val serviceIntent = Intent(context, AlarmSoundService::class.java).apply {
            action = AlarmSoundService.ACTION_PLAY
        }
        context.startService(serviceIntent)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = -2

        val stopSoundIntent = Intent(context, AlarmStopReceiver::class.java).apply {
            data = Uri.parse("sicita://stop/$notificationId")
        }
        val stopSoundPendingIntent: PendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            stopSoundIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, TEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("Tes Alarm Notifikasi")
            .setContentText("Suara alarm sedang berbunyi. Gunakan tombol volume untuk mengatur.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDeleteIntent(stopSoundPendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
    }
}