package com.example.sicita.ui

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.sicita.R
import com.example.sicita.data.models.Device
import com.example.sicita.data.models.SensorData
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.*

class DeviceAdapter(
    private var devices: MutableList<Device> = mutableListOf(),
    private val onDetailClicked: (Device) -> Unit,
    private val onLocationClicked: (Device) -> Unit,
    private val onAlertHistoryClicked: (Device) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var isLoading = true

    private companion object {
        const val VIEW_TYPE_ITEM = 0
        const val VIEW_TYPE_LOADING = 1
    }

    class DeviceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val deviceName: TextView = view.findViewById(R.id.tvDeviceName)
        val deviceLocation: TextView = view.findViewById(R.id.tvDeviceLocation)
        val status: TextView = view.findViewById(R.id.tvStatus)
        val waterLevel: TextView = view.findViewById(R.id.tvWaterLevel)
        val temperature: TextView = view.findViewById(R.id.tvTemperature)
        val rainfall: TextView = view.findViewById(R.id.tvRainfall)
        val turbidity: TextView = view.findViewById(R.id.tvTurbidity)
        val tds: TextView = view.findViewById(R.id.tvTds)
        val tvUpdatedAt: TextView = view.findViewById(R.id.tvLastUpdate)
        val layoutFloodWarning: LinearLayout = view.findViewById(R.id.layoutFloodWarning)
        val tvFloodNotificationCount: TextView = view.findViewById(R.id.tvFloodNotificationCount)
        val btnDetails: MaterialButton = view.findViewById(R.id.btnDetails)
        val btnAlertHistory: MaterialButton = view.findViewById(R.id.btnAlertHistory)

        // [DIHAPUS] Properti untuk ImageButton yang sudah tidak ada lagi di layout.
        // val btnLocation: ImageButton = view.findViewById(R.id.btnLocation)
    }

    class LoadingViewHolder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemViewType(position: Int): Int {
        return if (isLoading) VIEW_TYPE_LOADING else VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_ITEM) {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_device, parent, false)
            DeviceViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_device_skeleton, parent, false)
            LoadingViewHolder(view)
        }
    }

    override fun getItemCount(): Int {
        return if (isLoading) 5 else devices.size
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is DeviceViewHolder) {
            if (devices.isNotEmpty()) {
                bindDeviceData(holder, devices[position])
            }
        }
    }

    private fun bindDeviceData(holder: DeviceViewHolder, device: Device) {
        val context = holder.itemView.context

        holder.deviceName.text = device.name ?: device.device_id
        holder.deviceLocation.text = device.location ?: "Lokasi tidak diatur"

        val lastSeenTimestamp = device.latest_reading?.timestamp
        val isOffline = isDeviceConsideredOffline(lastSeenTimestamp)

        val background = holder.status.background.mutate() as GradientDrawable
        if (isOffline) {
            holder.status.text = "Offline"
            background.setColor(ContextCompat.getColor(context, R.color.status_offline_bg))
            holder.status.setTextColor(ContextCompat.getColor(context, R.color.status_offline))
        } else {
            holder.status.text = "Online"
            background.setColor(ContextCompat.getColor(context, R.color.status_online_bg))
            holder.status.setTextColor(ContextCompat.getColor(context, R.color.status_online))
        }

        val sensorData = device.latest_reading
        if (sensorData != null) {
            holder.waterLevel.text = sensorData.water_level_cm?.let { "%.1f cm".format(it) } ?: "--"
            holder.temperature.text = sensorData.temperature_c?.let { "%.1f °C".format(it) } ?: "--"
            holder.tds.text = sensorData.tds_ppm?.let { "%.1f ppm".format(it) } ?: "--"
            holder.turbidity.text = sensorData.turbidity_ntu?.let { "%.1f NTU".format(it) } ?: "--"
            holder.rainfall.text = sensorData.rainfall_value_raw?.let {
                when {
                    it <= 500 -> "Tidak Hujan"
                    it <= 1000 -> "Hujan Ringan"
                    else -> "Hujan Lebat"
                }
            } ?: "--"
            holder.tvUpdatedAt.text = "Update: ${formatTimestamp(sensorData.timestamp)}"
        } else {
            holder.waterLevel.text = "--"
            holder.temperature.text = "--"
            holder.tds.text = "--"
            holder.turbidity.text = "--"
            holder.rainfall.text = "--"
            holder.tvUpdatedAt.text = "Update: --"
        }

        holder.btnDetails.setOnClickListener { onDetailClicked(device) }

        // [PERBAIKAN] Click listener sekarang dipasang pada TextView lokasi.
        holder.deviceLocation.setOnClickListener { onLocationClicked(device) }

        holder.btnAlertHistory.setOnClickListener { onAlertHistoryClicked(device) }

        val count = device.alert_count ?: 0
        holder.tvFloodNotificationCount.text = "Peringatan Banjir: $count kali"
        holder.layoutFloodWarning.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    fun setLoading(loading: Boolean) {
        if (isLoading == loading && !devices.isEmpty()) return
        isLoading = loading
        notifyDataSetChanged()
    }

    fun updateDevices(newDevices: List<Device>) {
        val diffCallback = DeviceDiffCallback(this.devices, newDevices)
        val diffResult = DiffUtil.calculateDiff(diffCallback)
        this.devices.clear()
        this.devices.addAll(newDevices)
        diffResult.dispatchUpdatesTo(this)
    }

    private fun isDeviceConsideredOffline(timestamp: String?): Boolean {
        if (timestamp.isNullOrEmpty()) return true
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val lastSeenTime = sdf.parse(timestamp)?.time ?: return true
            val currentTime = System.currentTimeMillis()
            val fifteenMinutesInMillis = 15 * 60 * 1000
            (currentTime - lastSeenTime) > fifteenMinutesInMillis
        } catch (e: Exception) { true }
    }

    private fun formatTimestamp(timestamp: String?): String {
        if (timestamp.isNullOrEmpty()) return "--"
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val date = sdf.parse(timestamp)
            SimpleDateFormat("dd-MM-yyyy, HH:mm", Locale("id", "ID")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(date)
        } catch (e: Exception) { "Invalid time" }
    }

    fun updateSensorData(newSensorData: SensorData) {
        val index = devices.indexOfFirst { it.device_id == newSensorData.device_id }
        if (index != -1) {
            val oldDevice = devices[index]
            val newDevice = oldDevice.copy(latest_reading = newSensorData)
            devices[index] = newDevice
            notifyItemChanged(index)
        }
    }

    fun incrementAlertCount(deviceId: String) {
        val index = devices.indexOfFirst { it.device_id == deviceId }
        if (index != -1) {
            val oldDevice = devices[index]
            val currentCount = oldDevice.alert_count ?: 0
            val newDevice = oldDevice.copy(alert_count = currentCount + 1)
            devices[index] = newDevice
            notifyItemChanged(index)
        }
    }

    private class DeviceDiffCallback(private val oldList: List<Device>, private val newList: List<Device>) : DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size
        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].device_id == newList[newItemPosition].device_id
        }
        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}