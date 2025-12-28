package com.example.sicita.data.network

import android.content.Context
import android.content.Intent
import com.example.sicita.ui.LoginActivity
import com.example.sicita.utils.ToastManager // [IMPOR BARU]
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

object SessionManager {

    fun logout(context: Context, message: String) {
        // Menjalankan di Main thread untuk menampilkan Toast dan navigasi
        // Menggunakan Coroutine agar lebih modern, tapi Handler juga tidak masalah
        GlobalScope.launch(Dispatchers.Main) {

            // 1. Hapus data sesi dari SharedPreferences
            val sharedPref = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
            sharedPref.edit().clear().apply()

            // 2. [PERBAIKAN] Tampilkan pesan menggunakan ToastManager agar konsisten
            ToastManager.show(context, message, android.widget.Toast.LENGTH_LONG)

            // 3. Buat Intent untuk kembali ke LoginActivity
            val intent = Intent(context, LoginActivity::class.java).apply {
                // Flags ini akan menghapus semua activity sebelumnya dan memulai task baru
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            context.startActivity(intent)
        }
    }
}