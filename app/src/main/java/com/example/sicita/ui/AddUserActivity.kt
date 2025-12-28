package com.example.sicita.ui

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.sicita.R
import com.example.sicita.data.network.request.CreateUserRequest
import com.example.sicita.utils.ToastManager
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class AddUserActivity : AppCompatActivity() {

    private val viewModel: UserManagementViewModel by viewModels()

    private lateinit var etUsername: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etConfirmPassword: TextInputEditText
    private lateinit var spinnerRole: AutoCompleteTextView
    private lateinit var switchIsActive: SwitchMaterial

    private lateinit var tilUsername: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var tilConfirmPassword: TextInputLayout

    companion object {
        private const val DRAFT_PREFS = "AddUserDraftPrefs"
        private const val KEY_USERNAME = "KEY_USERNAME"
        private const val KEY_EMAIL = "KEY_EMAIL"
        private const val KEY_ROLE = "KEY_ROLE"
        private const val KEY_IS_ACTIVE = "KEY_IS_ACTIVE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_user)
        initializeViews()

        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupRoleSpinner()

        val btnSaveUser = findViewById<Button>(R.id.btnSaveUser)
        btnSaveUser.setOnClickListener { validateAndSaveUser() }

        observeViewModel()
        loadDraft()
    }

    override fun onPause() {
        super.onPause()
        saveDraft()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.add_user_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_clear_form -> {
                clearFormInputs()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun initializeViews() {
        etUsername = findViewById(R.id.etUsername)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        spinnerRole = findViewById(R.id.spinnerRole)
        switchIsActive = findViewById(R.id.switchIsActive)

        tilUsername = findViewById(R.id.tilUsername)
        tilEmail = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword)
    }

    private fun setupRoleSpinner() {
        switchIsActive.isChecked = true
        val roles = arrayOf("user", "admin")
        val adapter = ArrayAdapter(this, R.layout.dropdown_list_item, roles)
        spinnerRole.setAdapter(adapter)
    }

    private fun validateAndSaveUser() {
        if (!isNetworkAvailable(this)) {
            ToastManager.show(this, "Gagal menambahkan akun. Tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
            return
        }

        val username = etUsername.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmPassword = etConfirmPassword.text.toString()
        val role = spinnerRole.text.toString()
        val isActive = switchIsActive.isChecked

        tilUsername.error = null
        tilEmail.error = null
        tilPassword.error = null
        tilConfirmPassword.error = null

        var isValid = true
        if (username.isEmpty()) {
            tilUsername.error = "Username tidak boleh kosong."
            isValid = false
        } else if (username.length < 3) {
            tilUsername.error = "Username minimal harus 3 karakter."
            isValid = false
        }

        if (email.isEmpty()) {
            tilEmail.error = "Email tidak boleh kosong."
            isValid = false
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.error = "Format email tidak valid."
            isValid = false
        }

        if (password.isEmpty()) {
            tilPassword.error = "Password tidak boleh kosong."
            isValid = false
        } else if (password.length < 6) {
            tilPassword.error = "Password minimal harus 6 karakter."
            isValid = false
        }

        if (confirmPassword.isEmpty()) {
            tilConfirmPassword.error = "Konfirmasi password tidak boleh kosong."
            isValid = false
        } else if (password != confirmPassword) {
            tilConfirmPassword.error = "Password dan konfirmasi tidak cocok."
            isValid = false
        }

        if (role.isEmpty()) {
            ToastManager.show(this, "Peran (role) harus dipilih.")
            isValid = false
        }

        if (!isValid) return

        val request = CreateUserRequest(username, email, password, role, isActive)
        getToken()?.let { token ->
            viewModel.createUser(token, request)
        }
    }

    private fun observeViewModel() {
        viewModel.toastMessage.observe(this) { message ->
            message?.let {
                ToastManager.show(this, it, android.widget.Toast.LENGTH_LONG)
                viewModel.onToastMessageShown()
                clearDraft()
                setResult(Activity.RESULT_OK)
                finish()
            }
        }
        viewModel.error.observe(this) { error ->
            error?.let {
                ToastManager.show(this, it, android.widget.Toast.LENGTH_LONG)
            }
        }
    }

    private fun saveDraft() {
        val prefs = getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE).edit()
        prefs.putString(KEY_USERNAME, etUsername.text.toString())
        prefs.putString(KEY_EMAIL, etEmail.text.toString())
        prefs.putString(KEY_ROLE, spinnerRole.text.toString())
        prefs.putBoolean(KEY_IS_ACTIVE, switchIsActive.isChecked)
        prefs.apply()
    }

    private fun loadDraft() {
        val prefs = getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE)
        etUsername.setText(prefs.getString(KEY_USERNAME, ""))
        etEmail.setText(prefs.getString(KEY_EMAIL, ""))
        spinnerRole.setText(prefs.getString(KEY_ROLE, ""), false)
        switchIsActive.isChecked = prefs.getBoolean(KEY_IS_ACTIVE, true)
    }

    private fun clearDraft() {
        getSharedPreferences(DRAFT_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun clearFormInputs() {
        etUsername.setText("")
        etEmail.setText("")
        etPassword.setText("")
        etConfirmPassword.setText("")
        spinnerRole.setText("", false)
        switchIsActive.isChecked = true

        tilUsername.error = null
        tilEmail.error = null
        tilPassword.error = null
        tilConfirmPassword.error = null

        clearDraft()
        ToastManager.show(this, "Form telah dikosongkan")
    }

    private fun getToken(): String? {
        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("jwt_token", null)
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}