package com.example.sicita.ui

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.sicita.R
import com.example.sicita.data.models.User
import com.example.sicita.data.network.request.UpdateUserRequest
import com.example.sicita.databinding.ActivityEditUserBinding
import com.example.sicita.utils.ToastManager
import com.google.android.material.textfield.TextInputLayout
import java.util.Locale

class EditUserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditUserBinding
    private val viewModel: UserManagementViewModel by viewModels()
    private var user: User? = null

    private lateinit var tilUsername: TextInputLayout
    private lateinit var tilEmail: TextInputLayout

    private val formTextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            updateSaveButtonVisualState()
        }
    }

    companion object {
        const val EXTRA_USER = "EXTRA_USER"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditUserBinding.inflate(layoutInflater)
        setContentView(binding.root)

        initializeViews()

        user = intent.getParcelableExtra(EXTRA_USER)
        if (user == null) {
            ToastManager.show(this, "Gagal memuat data pengguna.")
            finish()
            return
        }

        setupToolbar()
        populateForm()
        setupObservers()
        setupClickListeners()
        setupInputListeners()
    }

    private fun initializeViews() {
        tilUsername = binding.tilUsername
        tilEmail = binding.tilEmail
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    private fun populateForm() {
        binding.toolbar.title = "Edit Pengguna"
        user?.let {
            binding.etUsername.setText(it.username)
            binding.etEmail.setText(it.email)
            binding.switchIsActive.isChecked = it.is_active

            val roles = arrayOf("user", "admin")
            val adapter = ArrayAdapter(this, R.layout.dropdown_list_item, roles)
            binding.actvRole.setAdapter(adapter)

            val currentRole = it.role.lowercase(Locale.getDefault())
            if (roles.contains(currentRole)) {
                binding.actvRole.setText(currentRole, false)
            }
        }
        updateSaveButtonVisualState()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.edit_user_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_revert_changes -> {
                revertChanges()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun revertChanges() {
        populateForm()
        tilUsername.error = null
        tilEmail.error = null
        ToastManager.show(this, "Perubahan dikembalikan")
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    private fun setupInputListeners() {
        binding.etUsername.addTextChangedListener(formTextWatcher)
        binding.actvRole.addTextChangedListener(formTextWatcher)
        binding.switchIsActive.setOnCheckedChangeListener { _, _ -> updateSaveButtonVisualState() }
    }

    private fun hasChanges(): Boolean {
        if (user == null) return false

        val newUsername = binding.etUsername.text.toString().trim()
        val newRole = binding.actvRole.text.toString()
        val newIsActive = binding.switchIsActive.isChecked

        return newUsername != user!!.username ||
                newRole != user!!.role ||
                newIsActive != user!!.is_active
    }

    private fun updateSaveButtonVisualState() {
        if (hasChanges()) {
            binding.btnSaveUser.alpha = 1.0f
        } else {
            binding.btnSaveUser.alpha = 0.5f
        }
    }

    private fun setupObservers() {
        viewModel.updateResult.observe(this) { result ->
            result.onSuccess {
                setResult(Activity.RESULT_OK)
                finish()
            }
        }
        viewModel.toastMessage.observe(this) { message ->
            message?.let {
                ToastManager.show(this, it)
                viewModel.onToastMessageShown()
            }
        }
        viewModel.error.observe(this) { error ->
            error?.let { ToastManager.show(this, it, android.widget.Toast.LENGTH_LONG) }
        }
    }

    private fun setupClickListeners() {
        binding.btnSaveUser.setOnClickListener { validateAndSave() }
    }

    private fun validateAndSave() {
        if (!hasChanges()) {
            ToastManager.show(this, "Tidak ada perubahan untuk disimpan")
            return
        }

        if (!isNetworkAvailable(this)) {
            ToastManager.show(this, "Gagal mengubah akun. Tidak ada koneksi internet.", android.widget.Toast.LENGTH_LONG)
            return
        }

        val newUsername = binding.etUsername.text.toString().trim()
        val selectedRole = binding.actvRole.text.toString()
        val isActive = binding.switchIsActive.isChecked

        tilUsername.error = null

        var isValid = true
        if (newUsername.isEmpty()) {
            tilUsername.error = "Username tidak boleh kosong."
            isValid = false
        } else if (newUsername.length < 3) {
            tilUsername.error = "Username minimal 3 karakter."
            isValid = false
        }

        if (selectedRole.isEmpty()) {
            ToastManager.show(this, "Peran (role) harus dipilih.")
            isValid = false
        }

        if (!isValid) return

        val token = getToken()
        if (token == null || user == null) {
            ToastManager.show(this, "Sesi tidak valid.")
            return
        }

        val request = UpdateUserRequest(
            username = newUsername,
            email = user!!.email, // Menggunakan email asli yang tidak berubah
            role = selectedRole,
            isActive = isActive
        )
        viewModel.updateUser(token, user!!.id, request)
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