package com.example.sicita.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.auth0.android.jwt.JWT
import com.example.sicita.data.network.SessionManager

abstract class BaseActivity : AppCompatActivity() {

    override fun onResume() {
        super.onResume()
        // Pengecekan sesi lokal tetap berguna untuk kasus token kadaluwarsa
        // tanpa perlu menunggu panggilan API gagal.
        checkSessionValidity()
    }

    private fun checkSessionValidity() {
        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val token = sharedPref.getString("jwt_token", null)

        // Jika token tidak ada sama sekali, langsung logout.
        if (token == null) {
            // Kita tidak perlu memanggil logoutUser di sini karena
            // jika tidak ada token, intent ke LoginActivity sudah akan terjadi
            // di activity berikutnya yang mencoba melakukan panggilan API.
            // Namun, untuk keamanan, kita bisa tetap memanggilnya.
            SessionManager.logout(applicationContext, "Sesi tidak ditemukan. Silakan login kembali.")
            finish() // Pastikan activity ini ditutup
            return
        }

        try {
            val jwt = JWT(token)
            // Cek apakah token sudah kadaluwarsa secara lokal
            if (jwt.isExpired(10)) { // Beri toleransi 10 detik
                SessionManager.logout(applicationContext, "Sesi Anda telah berakhir. Silakan login kembali.")
                finish()
            }
        } catch (e: Exception) {
            // Token tidak valid atau rusak
            SessionManager.logout(applicationContext, "Sesi tidak valid. Silakan login kembali.")
            finish()
        }
    }

    // Fungsi logoutUser sekarang digantikan oleh SessionManager,
    // jadi kita bisa hapus fungsi lama di sini untuk menghindari kebingungan.
    // private fun logoutUser(logoutMessage: String) { ... } // Hapus fungsi ini

    override fun onUserInteraction() {
        super.onUserInteraction()
        updateLastActiveTimestamp()
    }

    private fun updateLastActiveTimestamp() {
        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        // Pengecekan sederhana agar tidak error jika shared pref sudah di-clear
        if (sharedPref.contains("jwt_token")) {
            with(sharedPref.edit()) {
                putLong("last_active_timestamp", System.currentTimeMillis())
                apply()
            }
        }
    }
}