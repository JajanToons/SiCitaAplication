package com.example.sicita.services

import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.sicita.ui.NotificationUtils
import com.example.sicita.workers.FloodAlertWorker
import com.example.sicita.workers.SecondaryAlertWorker // <-- IMPORT BARU
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    private val TAG = "SiCita_FCM"

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "=============================================")
        Log.d(TAG, ">>> PESAN FCM BARU DITERIMA <<<")
        Log.d(TAG, "Dari: ${remoteMessage.from}")

        if (remoteMessage.data.isNotEmpty()) {
            val data = remoteMessage.data
            Log.d(TAG, "[DATA PAYLOAD DITEMUKAN]")
            Log.d(TAG, "   └─ Data: $data")
            val title = data["title"] ?: "Peringatan SiCita"
            val body = data["body"] ?: "Anda menerima pemberitahuan baru."
            processNotification(title, body)

        } else if (remoteMessage.notification != null) {
            val notification = remoteMessage.notification!!
            val title = notification.title ?: "Peringatan SiCita"
            val body = notification.body ?: "Anda menerima pemberitahuan baru."
            Log.d(TAG, "[NOTIFICATION PAYLOAD DITEMUKAN]")
            Log.d(TAG, "   ├─ Title: '$title'")
            Log.d(TAG, "   └─ Body: '$body'")
            processNotification(title, body)

        } else {
            Log.w(TAG, "Pesan FCM diterima tapi tidak berisi payload 'notification' maupun 'data'. Pesan diabaikan.")
        }
        Log.d(TAG, "=============================================")
    }

    private fun processNotification(title: String, body: String) {
        Log.d(TAG, "Memproses notifikasi dengan Title: '$title'")

        when {
            // Kondisi 1: Notifikasi Banjir (Tetap sama, menggunakan FloodAlertWorker)
            title.contains("BANJIR", ignoreCase = true) -> {
                Log.i(TAG, "Tipe terdeteksi: BANJIR. Menjadwalkan FloodAlertWorker...")
                val deviceName = extractDeviceNameFromFlood(title, body)
                val waterLevel = extractWaterLevelFromBody(body)
                Log.d(TAG, "   ├─ Device: '$deviceName'")
                Log.d(TAG, "   └─ Water Level: $waterLevel cm")
                scheduleFloodAlertWorker(deviceName, waterLevel)
            }

            // ▼▼▼ PERBAIKAN DI SINI ▼▼▼

            // Kondisi 2: Notifikasi Kenaikan Cepat (Sekarang menggunakan SecondaryAlertWorker)
            title.contains("Kenaikan Cepat", ignoreCase = true) -> {
                Log.i(TAG, "Tipe terdeteksi: KENAIKAN CEPAT. Menjadwalkan SecondaryAlertWorker...")
                val deviceName = extractDeviceNameFromSecondary(body)
                Log.d(TAG, "   └─ Device: '$deviceName'")
                scheduleSecondaryAlertWorker(
                    deviceName = deviceName,
                    alertType = "rapid_rise",
                    message = body
                )
            }

            // Kondisi 3: Notifikasi Kualitas Air (Sekarang menggunakan SecondaryAlertWorker)
            title.contains("Kualitas Air", ignoreCase = true) -> {
                Log.i(TAG, "Tipe terdeteksi: KUALITAS AIR. Menjadwalkan SecondaryAlertWorker...")
                val deviceName = extractDeviceNameFromSecondary(body)
                Log.d(TAG, "   └─ Device: '$deviceName'")
                scheduleSecondaryAlertWorker(
                    deviceName = deviceName,
                    alertType = "critical_water_quality",
                    message = body
                )
            }

            // Kondisi 4: Notifikasi Status Perangkat (Sekarang menggunakan SecondaryAlertWorker)
            title.contains("Perangkat Offline", ignoreCase = true) || title.contains("Perangkat Online", ignoreCase = true) -> {
                Log.i(TAG, "Tipe terdeteksi: STATUS PERANGKAT. Menjadwalkan SecondaryAlertWorker...")
                val deviceName = extractDeviceNameFromSecondary(body)
                scheduleSecondaryAlertWorker(
                    deviceName = deviceName,
                    alertType = "device_status",
                    message = body
                )
            }

            // ▲▲▲ AKHIR PERBAIKAN ▲▲▲

            else -> {
                Log.w(TAG, "TIPE NOTIFIKASI TIDAK DIKENALI. Menampilkan sebagai notifikasi umum.")
                NotificationUtils.sendSecondaryAlertNotification(
                    context = applicationContext,
                    deviceName = title, // Tampilkan judul asli sebagai nama perangkat
                    alertType = "general",
                    message = body
                )
            }
        }
    }

    private fun scheduleFloodAlertWorker(deviceName: String, waterLevel: Float) {
        val workData = Data.Builder()
            .putString("DEVICE_NAME", deviceName)
            .putFloat("WATER_LEVEL", waterLevel)
            .build()
        val workRequest = OneTimeWorkRequestBuilder<FloodAlertWorker>()
            .setInputData(workData)
            .build()
        WorkManager.getInstance(applicationContext).enqueue(workRequest)
        Log.d(TAG, "Tugas untuk FloodAlertWorker telah berhasil dikirim ke antrian.")
    }

    // ▼▼▼ FUNGSI BARU UNTUK MENJADWALKAN WORKER SEKUNDER ▼▼▼
    private fun scheduleSecondaryAlertWorker(deviceName: String, alertType: String, message: String) {
        val workData = Data.Builder()
            .putString("DEVICE_NAME", deviceName)
            .putString("ALERT_TYPE", alertType)
            .putString("MESSAGE", message)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<SecondaryAlertWorker>()
            .setInputData(workData)
            .build()

        WorkManager.getInstance(applicationContext).enqueue(workRequest)
        Log.d(TAG, "Tugas untuk SecondaryAlertWorker telah berhasil dikirim ke antrian.")
    }
    // ▲▲▲ AKHIR FUNGSI BARU ▲▲▲

    private fun extractDeviceNameFromFlood(title: String, body: String): String {
        if (title.contains(":")) {
            return title.split(":")[1].replace("🚨", "").trim()
        }
        if (body.contains("!")) {
            val parts = body.split("!")
            if (parts.size > 1) {
                return parts[1].split("(")[0].trim()
            }
        }
        return "Perangkat"
    }

    private fun extractDeviceNameFromSecondary(body: String): String {
        // Coba dari body: "!!! ... !!! Perangkat esp32_beta: ..."
        if (body.contains("Perangkat ") && body.contains(":")) {
            return body.substringAfter("Perangkat ").substringBefore(":").trim()
        }
        // Fallback untuk format "esp32_beta: ..."
        if (body.contains(":")) {
            return body.split(":")[0].trim()
        }
        return "Perangkat"
    }

    private fun extractWaterLevelFromBody(body: String): Float {
        try {
            val regex = "(\\d+\\.?\\d*)cm".toRegex()
            val matchResult = regex.find(body)
            return matchResult?.groups?.get(1)?.value?.toFloatOrNull() ?: 0.0f
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengekstrak water level dari body: '$body'", e)
        }
        return 0.0f
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.w(TAG, "TOKEN FCM BARU DIBUAT: $token")
        // Di sini Anda bisa memanggil fungsi dari ViewModel untuk mengirim ulang token ke server
    }
}