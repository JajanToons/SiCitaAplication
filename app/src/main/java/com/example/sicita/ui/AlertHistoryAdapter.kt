// Lokasi: app/src/main/java/com/example/sicita/ui/AlertHistoryAdapter.kt
package com.example.sicita.ui

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.sicita.R
import com.example.sicita.data.models.Alert
import com.example.sicita.databinding.ItemAlertHistoryRowBinding
import java.text.SimpleDateFormat
import java.util.*

class AlertHistoryAdapter : ListAdapter<Alert, AlertHistoryAdapter.AlertViewHolder>(AlertDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder {
        val binding = ItemAlertHistoryRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AlertViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
        val alertItem = getItem(position)
        holder.bind(alertItem)
    }

    class AlertViewHolder(private val binding: ItemAlertHistoryRowBinding) : RecyclerView.ViewHolder(binding.root) {

        // ▼▼▼ FUNGSI BARU UNTUK MEMFORMAT TANGGAL ▼▼▼
        /**
         * Mengubah String timestamp ISO 8601 (UTC) menjadi format lokal yang mudah dibaca.
         * Contoh: "2025-08-25T17:16:58.464Z" -> "26 Agu 2025, 00:16" (untuk zona waktu WIB)
         */
        private fun formatTimestamp(isoString: String?): String {
            if (isoString.isNullOrBlank()) {
                return "--"
            }
            return try {
                // Format input sesuai dengan string dari server (ISO 8601 UTC)
                val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
                inputFormat.timeZone = TimeZone.getTimeZone("UTC")

                // Format output yang kita inginkan (dalam Bahasa Indonesia)
                val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

                // Atur zona waktu output ke default perangkat pengguna
                outputFormat.timeZone = TimeZone.getDefault()

                val date = inputFormat.parse(isoString)
                date?.let { outputFormat.format(it) } ?: "--"
            } catch (e: Exception) {
                Log.e("AlertHistoryAdapter", "Gagal mem-parsing timestamp: $isoString", e)
                isoString // Kembalikan string asli jika gagal
            }
        }

        fun bind(alert: Alert) {
            val context = binding.root.context

            // ▼▼▼ PERUBAHAN PADA BINDING DATA ▼▼▼

            // 1. Gunakan fungsi formatTimestamp untuk menampilkan tanggal
            binding.tvTriggerTime.text = formatTimestamp(alert.triggeredAt)
            binding.tvResolvedTime.text = formatTimestamp(alert.resolvedAt)

            // 2. Gunakan 'when' untuk menerjemahkan tipe alert
            val formattedAlertType = when (alert.alertType) {
                "flood" -> "Banjir"
                "rapid_rise" -> "Kenaikan Cepat"
                "critical_water_quality" -> "Kualitas Air"
                else -> alert.alertType.replace("_", " ").capitalize() // Cadangan
            }
            binding.tvAlertType.text = formattedAlertType

            binding.tvAlertMessage.text = alert.message

            // Mengatur teks dan warna untuk label Level (Severity)
            binding.tvAlertLevel.text = alert.severity
            when (alert.severity.lowercase()) {
                "critical" -> {
                    binding.tvAlertLevel.background.setTint(ContextCompat.getColor(context, R.color.status_critical_bg))
                    binding.tvAlertLevel.setTextColor(ContextCompat.getColor(context, R.color.status_critical))
                }
                "warning" -> {
                    binding.tvAlertLevel.background.setTint(ContextCompat.getColor(context, R.color.status_warning_bg))
                    binding.tvAlertLevel.setTextColor(ContextCompat.getColor(context, R.color.status_warning))
                }
                else -> {
                    binding.tvAlertLevel.background.setTint(ContextCompat.getColor(context, R.color.status_offline_bg))
                    binding.tvAlertLevel.setTextColor(ContextCompat.getColor(context, R.color.status_offline))
                }
            }

            // Mengatur teks dan warna untuk label Status (berdasarkan isActive)
            if (alert.isActive) {
                binding.tvAlertStatus.text = "Aktif"
                binding.tvAlertStatus.background.setTint(ContextCompat.getColor(context, R.color.status_active_bg))
                binding.tvAlertStatus.setTextColor(ContextCompat.getColor(context, R.color.status_active))
            } else {
                binding.tvAlertStatus.text = "Selesai"
                binding.tvAlertStatus.background.setTint(ContextCompat.getColor(context, R.color.status_online_bg))
                binding.tvAlertStatus.setTextColor(ContextCompat.getColor(context, R.color.status_online))
            }
        }
    }

    class AlertDiffCallback : DiffUtil.ItemCallback<Alert>() {
        override fun areItemsTheSame(oldItem: Alert, newItem: Alert): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Alert, newItem: Alert): Boolean {
            return oldItem == newItem
        }
    }
}