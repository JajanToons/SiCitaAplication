package com.example.sicita.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import androidx.activity.viewModels
import androidx.appcompat.widget.Toolbar
import androidx.viewpager2.widget.ViewPager2
import com.example.sicita.R
import com.example.sicita.data.models.FloodAlertData
import com.example.sicita.data.network.SocketManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.gson.Gson
import io.socket.client.Socket

class MainActivity : BaseActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private lateinit var viewPager: ViewPager2

    // Inisialisasi ViewModel menggunakan KTX
    private val sharedViewModel: SharedViewModel by viewModels()

    private var searchMenuItem: MenuItem? = null
    private var etSearch: EditText? = null
    private var btnClearSearch: ImageButton? = null

    private lateinit var userRole: String
    private val TAG = "MainActivity"
    private lateinit var mSocket: Socket

    // Variabel flag untuk mencegah pembaruan query saat search view ditutup
    private var isClosingSearch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        val sharedPref = getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
        val token = sharedPref.getString("jwt_token", null)
        userRole = sharedPref.getString("user_role", "user") ?: "user"

        if (token == null) {
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return
        }

        viewPager = findViewById(R.id.viewPager)
        bottomNav = findViewById(R.id.bottom_navigation)

        if (userRole.equals("admin", ignoreCase = true)) {
            bottomNav.menu.clear()
            bottomNav.inflateMenu(R.menu.bottom_nav_menu_admin)
        } else {
            bottomNav.menu.clear()
            bottomNav.inflateMenu(R.menu.bottom_nav_menu_user)
        }

        mSocket = SocketManager.getSocket(token)
        SocketManager.establishConnection()
        setupSocketListeners()

        sharedViewModel.fetchInitialData(token)

        val pagerAdapter = ViewPagerAdapter(this, userRole)
        viewPager.adapter = pagerAdapter
        viewPager.offscreenPageLimit = 5 // Sesuai kode Anda

        setupListeners()
    }

    private fun updateToolbarTitle(baseTitle: String, isOffline: Boolean) {
        supportActionBar?.title = if (isOffline) "$baseTitle (Offline)" else baseTitle
    }

    private fun setupSocketListeners() {
        mSocket.on(Socket.EVENT_CONNECT) { Log.d(TAG, "Socket.IO: Berhasil terhubung ke server!") }
        mSocket.on(Socket.EVENT_CONNECT_ERROR) { args -> Log.e(TAG, "Socket.IO: Gagal terhubung: ${args.getOrNull(0)}") }
        mSocket.on(Socket.EVENT_DISCONNECT) { Log.w(TAG, "Socket.IO: Koneksi terputus dari server.") }

        mSocket.on("flood_alert") { args ->
            Log.d(TAG, "Socket.IO: Event 'flood_alert' diterima! Payload: ${args[0]}")
            val rawJson = args[0].toString()
            val alertData = try { Gson().fromJson(rawJson, FloodAlertData::class.java) } catch (e: Exception) { null }

            runOnUiThread {
                if (alertData != null) {
                    NotificationUtils.sendFloodNotification(
                        this,
                        alertData.deviceId ?: "Perangkat",
                        alertData.waterLevel_cm ?: 0.0f
                    )
                }
            }
        }
    }

    private fun setupListeners() {
        val searchablePages = if (userRole.equals("admin", ignoreCase = true)) setOf(0, 1, 2, 3) else setOf(0, 1)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val itemId = getMenuItemIdByPosition(position)
                if (itemId != -1) { bottomNav.menu.findItem(itemId)?.isChecked = true }

                val baseTitle = getTitleByPosition(position)
                val isCurrentlyOffline = sharedViewModel.isOfflineMode.value ?: false
                updateToolbarTitle(baseTitle, isCurrentlyOffline)

                val isSearchable = position in searchablePages
                searchMenuItem?.isVisible = isSearchable

                // Jika halaman tidak dapat dicari, tutup dan bersihkan search view
                if (!isSearchable && searchMenuItem?.isActionViewExpanded == true) {
                    searchMenuItem?.collapseActionView()
                }
            }
        })

        bottomNav.setOnItemSelectedListener { item ->
            val position = getPositionByMenuItemId(item.itemId)
            if (position != -1) { viewPager.setCurrentItem(position, false) }
            true
        }

        sharedViewModel.isOfflineMode.observe(this) { isOffline ->
            val currentTitle = getTitleByPosition(viewPager.currentItem)
            updateToolbarTitle(currentTitle, isOffline)
        }
    }

    private fun getTitleByPosition(position: Int): String {
        val menuItems = if (userRole.equals("admin", ignoreCase = true)) {
            listOf("Dashboard", "Riwayat", "Kelola Alat", "Kelola Akun", "Pengaturan")
        } else {
            listOf("Dashboard", "Riwayat", "Pengaturan")
        }
        return menuItems.getOrNull(position) ?: getString(R.string.app_name)
    }

    private fun getMenuItemIdByPosition(position: Int): Int {
        return if (userRole.equals("admin", ignoreCase = true)) {
            when (position) {
                0 -> R.id.nav_dashboard
                1 -> R.id.nav_history
                2 -> R.id.nav_manage_devices
                3 -> R.id.nav_manage_accounts
                4 -> R.id.nav_settings
                else -> -1
            }
        } else {
            when (position) {
                0 -> R.id.nav_dashboard
                1 -> R.id.nav_history
                2 -> R.id.nav_settings
                else -> -1
            }
        }
    }

    private fun getPositionByMenuItemId(itemId: Int): Int {
        return if (userRole.equals("admin", ignoreCase = true)) {
            when (itemId) {
                R.id.nav_dashboard -> 0
                R.id.nav_history -> 1
                R.id.nav_manage_devices -> 2
                R.id.nav_manage_accounts -> 3
                R.id.nav_settings -> 4
                else -> -1
            }
        } else {
            when (itemId) {
                R.id.nav_dashboard -> 0
                R.id.nav_history -> 1
                R.id.nav_settings -> 2
                else -> -1
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        searchMenuItem = menu.findItem(R.id.action_search)

        val actionView = searchMenuItem?.actionView
        etSearch = actionView?.findViewById(R.id.et_search_view)
        btnClearSearch = actionView?.findViewById(R.id.btn_clear_search)

        // Sesuaikan visibilitas awal search icon berdasarkan halaman saat ini
        val searchablePages = if (userRole.equals("admin", ignoreCase = true)) setOf(0, 1, 2, 3) else setOf(0, 1)
        searchMenuItem?.isVisible = (viewPager.currentItem in searchablePages)

        val currentQuery = sharedViewModel.searchQuery.value
        if (!currentQuery.isNullOrEmpty()) {
            searchMenuItem?.expandActionView()
            etSearch?.setText(currentQuery)
            etSearch?.clearFocus()
        }

        btnClearSearch?.setOnClickListener {
            etSearch?.text?.clear()
        }

        etSearch?.addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                btnClearSearch?.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                if (!isClosingSearch) {
                    sharedViewModel.searchQuery.value = s.toString()
                }
            }
        })

        searchMenuItem?.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            // Dipanggil saat search view dibuka
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                isClosingSearch = false
                etSearch?.setText(sharedViewModel.searchQuery.value)
                etSearch?.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
                return true
            }

            // Dipanggil saat search view ditutup (mis: tekan tombol back atau X)
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                // ▼▼▼ PERUBAHAN UTAMA ADA DI SINI ▼▼▼

                // HAPUS ATAU BERI KOMENTAR PADA BARIS INI:
                // sharedViewModel.searchQuery.value = ""

                // BARIS DI ATAS ADALAH PENYEBAB MASALAHNYA.
                // Dengan menghapusnya, query akan tetap tersimpan di ViewModel.

                // Sembunyikan keyboard
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(viewPager.windowToken, 0)

                // Anda bisa juga membersihkan fokus dari EditText
                etSearch?.clearFocus()

                // ▲▲▲ AKHIR PERUBAHAN ▲▲▲
                return true
            }
        })

        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        SocketManager.closeConnection()
        Log.d(TAG, "MainActivity dihancurkan, koneksi socket ditutup.")
    }
}