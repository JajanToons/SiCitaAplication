package com.example.sicita.workers

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.sicita.ui.NotificationUtils

class SecondaryAlertWorker(appContext: Context, workerParams: WorkerParameters) :
    Worker(appContext, workerParams) {

    private val TAG = "SecondaryAlertWorker"

    /**
     * Fungsi ini akan dijalankan oleh WorkManager untuk menampilkan notifikasi
     * non-darurat seperti kenaikan cepat, kualitas air, atau status perangkat.
     */
    override fun doWork(): Result {
        Log.d(TAG, "WorkManager mulai bekerja untuk menampilkan notifikasi sekunder.")

        return try {
            // Ambil semua data yang diperlukan dari inputData
            val deviceName = inputData.getString("DEVICE_NAME")
            val alertType = inputData.getString("ALERT_TYPE")
            val message = inputData.getString("MESSAGE")

            // Validasi data
            if (deviceName == null || alertType == null || message == null) {
                Log.e(TAG, "Data yang diperlukan untuk notifikasi sekunder tidak lengkap.")
                return Result.failure()
            }

            Log.d(TAG, "Mempersiapkan notifikasi tipe '$alertType' untuk perangkat: '$deviceName'")

            // Panggil fungsi yang sesuai dari NotificationUtils untuk menampilkan notifikasi standar
            NotificationUtils.sendSecondaryAlertNotification(
                context = applicationContext,
                deviceName = deviceName,
                alertType = alertType,
                message = message
            )

            Log.d(TAG, "Tugas Worker untuk notifikasi sekunder selesai dengan sukses.")
            Result.success()

        } catch (e: Exception) {
            Log.e(TAG, "Terjadi error saat menjalankan SecondaryAlertWorker", e)
            Result.failure()
        }
    }
}