package com.example.sicita.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.ResetPasswordRequest
import com.example.sicita.utils.ToastManager
import com.example.sicita.utils.setupButtonAnimation
import com.google.gson.Gson
import kotlinx.coroutines.launch

// ▼▼▼ IMPORT ADDED HERE ▼▼▼
import com.example.sicita.ui.LoginActivity
// ▲▲▲ END OF CHANGE ▲▲▲

class ResetPasswordActivity : AppCompatActivity() {

    private var resetToken: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reset_password)

        // ▼▼▼ LOGIC CORRECTED HERE ▼▼▼
        // Old Code:
        // resetToken = intent.data?.getQueryParameter("token") // or lastPathSegment

        // New Code:
        // Get the token from the String extra sent by LauncherActivity
        resetToken = intent.getStringExtra("RESET_TOKEN")
        // ▲▲▲ END OF CHANGE ▲▲▲

        if (resetToken.isNullOrEmpty()) {
            ToastManager.show(this, "Token reset tidak valid.", android.widget.Toast.LENGTH_LONG)
            finish()
            return
        }

        val etNewPassword = findViewById<EditText>(R.id.etNewPassword)
        val etConfirmNewPassword = findViewById<EditText>(R.id.etConfirmNewPassword)
        val btnSavePassword = findViewById<FrameLayout>(R.id.btnSavePassword)
        val tvBackToLogin = findViewById<TextView>(R.id.tvBackToLogin)
        val pbReset = findViewById<ProgressBar>(R.id.pbReset)

        setupButtonAnimation(btnSavePassword)

        tvBackToLogin.setOnClickListener {
            navigateToLogin()
        }

        btnSavePassword.setOnClickListener {
            val newPassword = etNewPassword.text.toString().trim()
            val confirmPassword = etConfirmNewPassword.text.toString().trim()

            if (newPassword.isEmpty() || confirmPassword.isEmpty()) {
                ToastManager.show(this, "Semua kolom harus diisi")
                return@setOnClickListener
            }
            if (newPassword.length < 6) {
                ToastManager.show(this, "Password minimal 6 karakter")
                return@setOnClickListener
            }
            if (newPassword != confirmPassword) {
                ToastManager.show(this, "Konfirmasi password tidak cocok")
                return@setOnClickListener
            }

            pbReset.visibility = View.VISIBLE
            btnSavePassword.isClickable = false

            lifecycleScope.launch {
                try {
                    val request = ResetPasswordRequest(resetToken!!, newPassword)
                    val response = ApiClient.apiService.resetPassword(request)

                    if (response.isSuccessful) {
                        ToastManager.show(this@ResetPasswordActivity, "Password berhasil diubah. Silakan login.", android.widget.Toast.LENGTH_LONG)
                        navigateToLogin()
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val message = try {
                            val errorResponse = Gson().fromJson(errorBody, Map::class.java)
                            errorResponse["message"] as? String ?: "Token tidak valid atau sudah kedaluwarsa."
                        } catch (e: Exception) { "Gagal mengubah password." }
                        ToastManager.show(this@ResetPasswordActivity, message, android.widget.Toast.LENGTH_LONG)
                        Log.e("ResetPassword", "Gagal: ${response.code()} - $errorBody")
                    }
                } catch (e: Exception) {
                    ToastManager.show(this@ResetPasswordActivity, "Gagal mengubah password: tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
                    Log.e("ResetPassword", "Exception: ${e.message}", e)
                } finally {
                    pbReset.visibility = View.GONE
                    btnSavePassword.isClickable = true
                }
            }
        }
    }

    private fun navigateToLogin() {
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(intent)
        finish()
    }
}