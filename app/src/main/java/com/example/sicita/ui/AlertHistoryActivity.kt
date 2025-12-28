package com.example.sicita.ui

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import com.example.sicita.R
import com.example.sicita.databinding.ActivityAlertHistoryBinding

class AlertHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlertHistoryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAlertHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val deviceId = intent.getStringExtra(EXTRA_DEVICE_ID)
        val deviceName = intent.getStringExtra(EXTRA_DEVICE_NAME)

        setSupportActionBar(binding.toolbarAlertHistory)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)
        supportActionBar?.title = "Alert (${deviceName ?: "N/A"})"

        if (savedInstanceState == null) {
            if (deviceId != null && deviceName != null) {
                val fragment = AlertHistoryFragment.newInstance(deviceId, deviceName)
                supportFragmentManager.beginTransaction()
                    .replace(binding.fragmentContainerView.id, fragment)
                    .commit()
            }
        }
    }

    // ▼▼▼ FUNGSI BARU UNTUK MENAMPILKAN MENU DI TOOLBAR ▼▼▼
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.alert_history_menu, menu)
        return true
    }

    // ▼▼▼ FUNGSI BARU UNTUK MENG-HANDLE KLIK PADA ITEM MENU ▼▼▼
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Cari instance fragment yang sedang aktif
        val fragment = supportFragmentManager.findFragmentById(binding.fragmentContainerView.id) as? AlertHistoryFragment

        return when (item.itemId) {
            R.id.action_reset_filters -> {
                // Panggil fungsi resetFilters() di dalam fragment
                fragment?.resetFilters()
                true
            }
            R.id.action_download_csv -> {
                // Panggil fungsi startCsvExportProcess() di dalam fragment
                fragment?.startCsvExportProcess()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }


    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    companion object {
        const val EXTRA_DEVICE_ID = "extra_device_id"
        const val EXTRA_DEVICE_NAME = "extra_device_name"
    }
}