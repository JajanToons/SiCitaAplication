package com.example.sicita.ui

import android.os.Bundle
import android.util.Log
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.RegisterRequest
import com.example.sicita.utils.ToastManager
import com.example.sicita.utils.setupButtonAnimation
import com.google.gson.Gson
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val etUsername = findViewById<EditText>(R.id.etRegisterUsername)
        val etEmail = findViewById<EditText>(R.id.etRegisterEmail)
        val etPassword = findViewById<EditText>(R.id.etRegisterPassword)
        val btnRegister = findViewById<FrameLayout>(R.id.btnRegister)
        val tvLoginHere = findViewById<TextView>(R.id.tvLoginHere)

        setupButtonAnimation(btnRegister)

        tvLoginHere.setOnClickListener {
            finish()
        }

        btnRegister.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (username.isEmpty() || email.isEmpty() || password.isEmpty()) {
                ToastManager.show(this, "Semua kolom harus diisi")
                return@setOnClickListener
            }
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                ToastManager.show(this, "Format email tidak valid")
                return@setOnClickListener
            }
            if (password.length < 6) {
                ToastManager.show(this, "Password minimal 6 karakter")
                return@setOnClickListener
            }

            btnRegister.isClickable = false

            lifecycleScope.launch {
                try {
                    val registerRequest = RegisterRequest(username, email, password)
                    val response = ApiClient.apiService.registerUser(registerRequest)

                    if (response.isSuccessful) {
                        ToastManager.show(this@RegisterActivity, "Permintaan registrasi terkirim. Akun akan aktif setelah disetujui admin.", android.widget.Toast.LENGTH_LONG)
                        finish()
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val message = try {
                            val errorResponse = Gson().fromJson(errorBody, Map::class.java)
                            errorResponse["message"] as? String ?: "Terjadi kesalahan."
                        } catch (e: Exception) {
                            "Registrasi gagal. Email atau username mungkin sudah digunakan."
                        }
                        ToastManager.show(this@RegisterActivity, message, android.widget.Toast.LENGTH_LONG)
                        Log.e("RegisterActivity", "Registrasi gagal: ${response.code()} - $errorBody")
                    }
                } catch (e: Exception) {
                    ToastManager.show(this@RegisterActivity, "Gagal menambahkan akun: tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
                    Log.e("RegisterActivity", "Exception saat registrasi", e)
                } finally {
                    btnRegister.isClickable = true
                }
            }
        }
    }
}