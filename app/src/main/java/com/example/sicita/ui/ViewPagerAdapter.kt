package com.example.sicita.ui

import android.util.Log // <-- TAMBAHKAN IMPORT INI
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.sicita.ui.ManageAccountsFragment
import com.example.sicita.ui.DashboardFragment
import com.example.sicita.ui.ManageDevicesFragment
import com.example.sicita.ui.HistoryFragment
import com.example.sicita.ui.SettingsFragment

class ViewPagerAdapter(
    fragmentActivity: FragmentActivity,
    private val userRole: String
) : FragmentStateAdapter(fragmentActivity) {

    private val isAdmin = userRole.equals("admin", ignoreCase = true)
    // TAMBAHKAN TAG INI
    private val TAG = "ViewPagerAdapter"

    override fun getItemCount(): Int {
        return if (isAdmin) 5 else 3
    }

    override fun createFragment(position: Int): Fragment {
        // TAMBAHKAN LOG INI UNTUK MELIHAT POSISI APA YANG DIMINTA
        Log.d(TAG, "createFragment dipanggil untuk posisi: $position")

        val fragment = if (isAdmin) {
            when (position) {
                0 -> DashboardFragment()
                1 -> HistoryFragment()
                2 -> ManageDevicesFragment()
                3 -> ManageAccountsFragment()
                4 -> SettingsFragment()
                else -> throw IllegalStateException("Posisi tidak valid untuk admin: $position")
            }
        } else {
            when (position) {
                0 -> DashboardFragment()
                1 -> HistoryFragment()
                2 -> SettingsFragment()
                else -> throw IllegalStateException("Posisi tidak valid untuk user: $position")
            }
        }

        // TAMBAHKAN LOG INI UNTUK MELIHAT FRAGMENT APA YANG DIBUAT
        Log.d(TAG, "=> Membuat Fragment: ${fragment.javaClass.simpleName}")
        return fragment
    }
}