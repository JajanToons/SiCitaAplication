package com.example.sicita.ui

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.ForgotPasswordRequest
import com.example.sicita.utils.ToastManager
import com.example.sicita.utils.setupButtonAnimation
import com.google.gson.Gson
import kotlinx.coroutines.launch

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var notificationBanner: CardView
    private lateinit var notificationTextView: TextView
    private lateinit var ivCloseBanner: ImageView
    private var isBannerShowing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        val etEmail = findViewById<EditText>(R.id.etEmailForgot)
        val btnSendReset = findViewById<FrameLayout>(R.id.btnSendReset)
        val tvBackToLogin = findViewById<TextView>(R.id.tvBackToLogin)
        val pbForgot = findViewById<ProgressBar>(R.id.pbForgot)
        notificationBanner = findViewById(R.id.notificationBanner)
        notificationTextView = findViewById(R.id.notificationTextView)
        ivCloseBanner = findViewById(R.id.ivCloseBanner)

        setupButtonAnimation(btnSendReset)

        tvBackToLogin.setOnClickListener {
            finish()
        }

        ivCloseBanner.setOnClickListener {
            hideTopNotification()
        }

        btnSendReset.setOnClickListener {
            val email = etEmail.text.toString().trim()

            if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                ToastManager.show(this, "Masukkan alamat email yang valid.")
                return@setOnClickListener
            }

            pbForgot.visibility = View.VISIBLE
            btnSendReset.isClickable = false

            lifecycleScope.launch {
                try {
                    val request = ForgotPasswordRequest(email)
                    val response = ApiClient.apiService.requestPasswordReset(request)

                    if (response.isSuccessful) {
                        showTopNotification("Jika Email anda terdaftar dan akun anda aktif, instruksi reset password akan dikirimkan.", true)
                        etEmail.text.clear()
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val message = try {
                            val errorResponse = Gson().fromJson(errorBody, Map::class.java)
                            errorResponse["message"] as? String ?: "Email tidak terdaftar."
                        } catch (e: Exception) { "Gagal mengirim permintaan." }

                        showTopNotification(message, false)
                        Log.e("ForgotPassword", "Gagal: ${response.code()} - $errorBody")
                    }

                } catch (e: Exception) {
                    Log.e("ForgotPassword", "Exception: ${e.message}", e)
                    showTopNotification("Gagal Mengirim Email: tidak ada koneksi internet.", false)
                } finally {
                    pbForgot.visibility = View.GONE
                    btnSendReset.isClickable = true
                }
            }
        }
    }

    // --- PERUBAHAN DIMULAI DI SINI ---

    /**
     * Fungsi utama untuk menampilkan notifikasi.
     * Jika banner sudah ada, sembunyikan dulu, lalu tampilkan yang baru.
     */
    private fun showTopNotification(message: String, isSuccess: Boolean) {
        if (isBannerShowing) {
            // Sembunyikan banner yang ada, dan setelah selesai, panggil showNewNotificationBanner
            hideTopNotification {
                showNewNotificationBanner(message, isSuccess)
            }
        } else {
            // Jika tidak ada banner, langsung tampilkan
            showNewNotificationBanner(message, isSuccess)
        }
    }

    /**
     * Fungsi ini HANYA menangani animasi untuk menampilkan banner.
     */
    private fun showNewNotificationBanner(message: String, isSuccess: Boolean) {
        notificationTextView.text = message
        val backgroundColor = if (isSuccess) {
            ContextCompat.getColor(this, R.color.status_online)
        } else {
            ContextCompat.getColor(this, R.color.status_offline)
        }
        notificationBanner.setCardBackgroundColor(backgroundColor)

        notificationBanner.visibility = View.VISIBLE
        // Mulai animasi dari luar layar
        notificationBanner.translationY = -notificationBanner.height.toFloat()
        notificationBanner.animate()
            .translationY(0f)
            .setDuration(300)
            .withStartAction { isBannerShowing = true } // Tandai banner sedang ditampilkan
            .start()
    }

    /**
     * Fungsi untuk menyembunyikan notifikasi.
     * Ditambahkan parameter lambda 'onHidden' untuk dijalankan setelah animasi selesai.
     */
    private fun hideTopNotification(onHidden: (() -> Unit)? = null) {
        if (!isBannerShowing) {
            onHidden?.invoke()
            return
        }

        notificationBanner.animate()
            .translationY(-notificationBanner.height.toFloat())
            .setDuration(300)
            .withEndAction {
                notificationBanner.visibility = View.GONE
                isBannerShowing = false
                onHidden?.invoke() // Jalankan callback setelah selesai
            }
            .start()
    }
    // --- AKHIR PERUBAHAN ---
}