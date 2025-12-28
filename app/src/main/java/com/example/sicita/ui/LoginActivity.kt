package com.example.sicita.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sicita.R
import com.example.sicita.data.models.User
import com.example.sicita.data.network.ApiClient
import com.example.sicita.data.network.request.GoogleLoginRequest
import com.example.sicita.data.network.request.LoginRequest
import com.example.sicita.utils.ToastManager
import com.example.sicita.utils.setupButtonAnimation
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var googleSignInClient: GoogleSignInClient
    private lateinit var pbLogin: ProgressBar

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            handleGoogleSignInResult(task)
        } else {
            ToastManager.show(this, "Login dengan Google dibatalkan.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val etEmailUsername = findViewById<EditText>(R.id.etEmailUsername)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<FrameLayout>(R.id.btnLogin)
        val tvRegisterHere = findViewById<TextView>(R.id.tvRegisterHere)
        val btnGoogleLogin = findViewById<LinearLayout>(R.id.btnGoogleLogin)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)
        pbLogin = findViewById(R.id.pbLogin)

        setupButtonAnimation(btnLogin)
        setupGoogleSignIn()

        btnLogin.setOnClickListener {
            val emailOrUsername = etEmailUsername.text.toString().trim()
            val password = etPassword.text.toString().trim()
            handleRegularLogin(emailOrUsername, password, btnLogin)
        }

        btnGoogleLogin.setOnClickListener {
            signInWithGoogle()
        }

        tvRegisterHere.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        tvForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
    }

    private fun setupGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("75524245459-s9rmsj8oto5fuc68p9hq0gt620l1i6ej.apps.googleusercontent.com")
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)
    }

    private fun signInWithGoogle() {
        googleSignInClient.signOut().addOnCompleteListener(this) {
            val signInIntent = googleSignInClient.signInIntent
            googleSignInLauncher.launch(signInIntent)
        }
    }

    private fun handleGoogleSignInResult(completedTask: Task<GoogleSignInAccount>) {
        try {
            val account = completedTask.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) {
                loginToServerWithGoogle(idToken)
            } else {
                ToastManager.show(this, "Gagal mendapatkan Google ID Token.")
            }
        } catch (e: ApiException) {
            Log.w("LoginActivity", "signInResult:failed code=" + e.statusCode)
            ToastManager.show(this, "Login Google Gagal. Kode Error: " + e.statusCode, android.widget.Toast.LENGTH_LONG)
        }
    }

    private fun loginToServerWithGoogle(idToken: String) {
        pbLogin.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val request = GoogleLoginRequest(idToken)
                val response = ApiClient.apiService.loginWithGoogle(request)
                if (response.isSuccessful) {
                    val loginResponse = response.body()
                    if (loginResponse?.token != null && loginResponse.user != null) {
                        saveAuthSession(loginResponse.token, loginResponse.user)
                        navigateToMainActivity()
                    } else {
                        ToastManager.show(this@LoginActivity, "Login Gagal: Respons server tidak valid.", android.widget.Toast.LENGTH_LONG)
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("LoginActivity", "Login Google gagal: ${response.code()} - $errorBody")
                    ToastManager.show(this@LoginActivity, "Login Google Gagal.", android.widget.Toast.LENGTH_LONG)
                }
            } catch (e: Exception) {
                Log.e("LoginActivity", "Exception saat login Google", e)
                ToastManager.show(this@LoginActivity, "Login Gagal: tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
            } finally {
                pbLogin.visibility = View.GONE
            }
        }
    }

    private fun handleRegularLogin(emailOrUsername: String, password: String, btn: FrameLayout) {
        if (emailOrUsername.isEmpty() || password.isEmpty()) {
            ToastManager.show(this, "Email/Username dan Password tidak boleh kosong")
            return
        }

        pbLogin.visibility = View.VISIBLE
        btn.isClickable = false

        lifecycleScope.launch {
            try {
                val loginRequest = LoginRequest(emailOrUsername, password)
                val response = ApiClient.apiService.loginUser(loginRequest)

                if (response.isSuccessful) {
                    val loginResponse = response.body()
                    if (loginResponse?.token != null && loginResponse.user != null) {
                        saveAuthSession(loginResponse.token, loginResponse.user)
                        navigateToMainActivity()
                    } else {
                        // [PERBAIKAN] Pesan disamakan dengan kegagalan login lainnya
                        ToastManager.show(this@LoginActivity, "Login Gagal: Email atau Password salah.", android.widget.Toast.LENGTH_LONG)
                    }
                } else {
                    Log.e("LoginActivity", "Login gagal: ${response.code()}")
                    ToastManager.show(this@LoginActivity, "Login Gagal: Email atau Password salah.", android.widget.Toast.LENGTH_LONG)
                }
            } catch (e: Exception) {
                Log.e("LoginActivity", "Exception saat login", e)
                ToastManager.show(this@LoginActivity, "Gagal Login: tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
            } finally {
                pbLogin.visibility = View.GONE
                btn.isClickable = true
            }
        }
    }

    private fun saveAuthSession(token: String, user: User) {
        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putString("jwt_token", token)
            putInt("user_id", user.id)
            putString("username", user.username)
            putString("email", user.email)
            putString("user_role", user.role)
            putLong("last_active_timestamp", System.currentTimeMillis())
            commit()
        }
    }

    private fun navigateToMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}