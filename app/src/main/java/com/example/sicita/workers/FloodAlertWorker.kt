package com.example.sicita.workers

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.sicita.ui.NotificationUtils

class FloodAlertWorker(appContext: Context, workerParams: WorkerParameters) :
    Worker(appContext, workerParams) {

    private val TAG = "FloodAlertWorker"

    /**
     * Fungsi ini dijalankan oleh WorkManager di background thread.
     * OS menjamin fungsi ini akan selesai dieksekusi.
     */
    override fun doWork(): Result {
        Log.d(TAG, "WorkManager mulai bekerja untuk menampilkan notifikasi banjir.")

        return try {
            // Ambil data yang dikirim dari MyFirebaseMessagingService
            val deviceName = inputData.getString("DEVICE_NAME")
            val waterLevel = inputData.getFloat("WATER_LEVEL", 0.0f)

            // Validasi data
            if (deviceName == null) {
                Log.e(TAG, "Nama perangkat (DEVICE_NAME) tidak ditemukan dalam data worker.")
                return Result.failure()
            }

            Log.d(TAG, "Mempersiapkan notifikasi untuk perangkat: '$deviceName', level: $waterLevel cm.")

            // Panggil fungsi `sendFloodNotification` yang sudah ada dan sudah kita perbaiki sebelumnya.
            // Fungsi ini akan memeriksa preferensi notifikasi dan memutar suara.
            NotificationUtils.sendFloodNotification(applicationContext, deviceName, waterLevel)

            Log.d(TAG, "Tugas Worker selesai, panggilan ke sendFloodNotification berhasil.")
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Terjadi error saat menjalankan FloodAlertWorker", e)
            Result.failure()
        }
    }
}