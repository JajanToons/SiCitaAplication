package com.example.sicita.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.sicita.data.network.ApiClient
import com.example.sicita.ui.NotificationUtils

class ApiCheckWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "ApiCheckWorker"
        private const val DEVICE_STATE_PREFS = "device_state_prefs"
        private const val STATE_ALERT = "state_alert"
        private const val STATE_NORMAL = "state_normal"
    }

    override suspend fun doWork(): Result {
        Log.d(WORK_NAME, "Worker sedang berjalan untuk memeriksa data...")

        // 1. Cek apakah notifikasi diizinkan oleh pengguna di pengaturan aplikasi
        val settingsPref = applicationContext.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val notificationsEnabled = settingsPref.getBoolean("notifications_enabled", false)
        if (!notificationsEnabled) {
            Log.d(WORK_NAME, "Notifikasi dinonaktifkan oleh pengguna, pekerjaan dihentikan.")
            return Result.success() // Berhenti dengan sukses karena ini bukan error
        }

        val authPref = applicationContext.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val token = authPref.getString("jwt_token", null)
        if (token == null) {
            Log.e(WORK_NAME, "Token tidak ditemukan, pekerjaan dihentikan.")
            return Result.failure()
        }

        // SharedPreferences untuk menyimpan status terakhir setiap perangkat (ALERT atau NORMAL)
        val deviceStatePref = applicationContext.getSharedPreferences(DEVICE_STATE_PREFS, Context.MODE_PRIVATE)

        try {
            val response = ApiClient.apiService.getAllDevices("Bearer $token")
            if (response.isSuccessful) {
                val devices = response.body() ?: emptyList()
                for (device in devices) {
                    val latestReadingResponse = ApiClient.apiService.getLatestReading("Bearer $token", device.device_id)
                    if (latestReadingResponse.isSuccessful) {
                        val sensorData = latestReadingResponse.body()
                        val distanceInCm = sensorData?.water_level_cm

                        // Kunci unik untuk setiap perangkat di SharedPreferences
                        val deviceStateKey = "state_${device.device_id}"
                        // Ambil status terakhir, default-nya adalah NORMAL
                        val lastKnownState = deviceStatePref.getString(deviceStateKey, STATE_NORMAL)

                        if (distanceInCm != null) {
                            val DANGEROUS_DISTANCE_CM = 100.0f
                            val isDangerous = distanceInCm < DANGEROUS_DISTANCE_CM

                            // Logika baru untuk mencegah spam
                            if (isDangerous && lastKnownState == STATE_NORMAL) {
                                // Kondisi berbahaya dan pengguna BELUM diberi tahu.
                                // KIRIM NOTIFIKASI!
                                Log.d(WORK_NAME, "Kondisi berbahaya terdeteksi untuk ${device.device_id}! Mengirim notifikasi.")
                                NotificationUtils.sendFloodNotification(
                                    applicationContext,
                                    device.name ?: device.device_id,
                                    distanceInCm
                                )

                                // Update status menjadi ALERT agar tidak dikirim notifikasi lagi
                                deviceStatePref.edit().putString(deviceStateKey, STATE_ALERT).apply()

                            } else if (!isDangerous && lastKnownState == STATE_ALERT) {
                                // Kondisi sudah aman, reset status agar siap untuk peringatan berikutnya.
                                Log.d(WORK_NAME, "Kondisi untuk ${device.device_id} kembali normal. Mereset status.")
                                deviceStatePref.edit().putString(deviceStateKey, STATE_NORMAL).apply()

                            } else {
                                // Kasus lainnya (berbahaya->berbahaya atau normal->normal), tidak melakukan apa-apa.
                                Log.d(WORK_NAME, "Status untuk ${device.device_id} tidak berubah (${lastKnownState}), tidak ada notifikasi dikirim.")
                            }
                        }
                    }
                }
                return Result.success()
            } else {
                Log.w(WORK_NAME, "Gagal mengambil daftar perangkat, akan coba lagi nanti.")
                return Result.retry()
            }
        } catch (e: Exception) {
            Log.e(WORK_NAME, "Terjadi error saat menjalankan worker", e)
            return Result.retry()
        }
    }
}