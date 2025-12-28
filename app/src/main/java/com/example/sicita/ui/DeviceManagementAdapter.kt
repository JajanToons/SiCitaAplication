package com.example.sicita.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.SensorData
import java.text.SimpleDateFormat
import java.util.*

class DeviceManagementAdapter(
    private var devices: MutableList<Device>,
    private val onEditClicked: (Device) -> Unit,
    private val onDeleteClicked: (Device) -> Unit
) : RecyclerView.Adapter<DeviceManagementAdapter.DeviceViewHolder>() {

    private var isCurrentlyLoading: Boolean = false

    class DeviceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val deviceId: TextView = view.findViewById(R.id.tvDeviceId)
        val location: TextView = view.findViewById(R.id.tvDeviceLocation)
        val status: TextView = view.findViewById(R.id.tvDeviceStatus)
        val btnEdit: ImageButton = view.findViewById(R.id.btnEdit)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_manage_device, parent, false)
        return DeviceViewHolder(view)
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = devices[position]
        val context = holder.itemView.context

        holder.deviceId.text = device.device_id
        holder.location.text = device.location ?: "N/A"

        val isOffline = isDeviceConsideredOffline(device.latest_reading?.timestamp)

        if (isOffline) {
            holder.status.text = "Offline"
            holder.status.setTextColor(context.getColor(R.color.status_offline))
        } else {
            holder.status.text = "Online"
            holder.status.setTextColor(context.getColor(R.color.status_online))
        }

        // Logika untuk menonaktifkan tombol saat loading
        holder.btnEdit.isEnabled = !isCurrentlyLoading
        holder.btnDelete.isEnabled = !isCurrentlyLoading
        // Beri efek visual seolah-olah tombol nonaktif
        holder.btnEdit.alpha = if (isCurrentlyLoading) 0.5f else 1.0f
        holder.btnDelete.alpha = if (isCurrentlyLoading) 0.5f else 1.0f

        holder.btnEdit.setOnClickListener { onEditClicked(device) }
        holder.btnDelete.setOnClickListener { onDeleteClicked(device) }
    }

    private fun isDeviceConsideredOffline(timestamp: String?): Boolean {
        if (timestamp.isNullOrEmpty()) return true
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val lastSeenTime = sdf.parse(timestamp)?.time ?: return true
            val currentTime = System.currentTimeMillis()
            // Perangkat dianggap offline jika tidak ada data baru dalam 15 menit terakhir
            val fifteenMinutesInMillis = 15 * 60 * 1000
            (currentTime - lastSeenTime) > fifteenMinutesInMillis
        } catch (e: Exception) {
            true
        }
    }

    override fun getItemCount() = devices.size

    fun setLoadingState(isLoading: Boolean) {
        this.isCurrentlyLoading = isLoading
        notifyDataSetChanged() // Perintahkan RecyclerView untuk menggambar ulang semua item yang terlihat
    }

    fun updateDevices(newDevices: List<Device>) {
        this.devices.clear()
        this.devices.addAll(newDevices)
        notifyDataSetChanged()
    }

    fun updateSensorData(newSensorData: SensorData) {
        val index = devices.indexOfFirst { it.device_id == newSensorData.device_id }
        if (index != -1) {
            devices[index].latest_reading = newSensorData
            notifyItemChanged(index)
        }
    }
}