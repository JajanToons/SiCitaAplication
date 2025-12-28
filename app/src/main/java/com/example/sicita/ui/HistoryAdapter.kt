package com.example.sicita.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.sicita.R
import com.example.sicita.data.models.SensorData
import java.text.SimpleDateFormat
import java.util.*

class HistoryAdapter(private var historyData: List<SensorData>) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    private var visibleColumns = booleanArrayOf(true, true, true, true, true)

    class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val timestamp: TextView = view.findViewById(R.id.tvTimestamp)
        val waterLevel: TextView = view.findViewById(R.id.tvWaterLevel)
        val temperature: TextView = view.findViewById(R.id.tvTemperature)
        val turbidity: TextView = view.findViewById(R.id.tvTurbidity)
        val tds: TextView = view.findViewById(R.id.tvTds)
        val rainfall: TextView = view.findViewById(R.id.tvRainfall)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_history_row, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val data = historyData[position]

        val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val outputFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm:ss", Locale("in", "ID"))
        outputFormat.timeZone = TimeZone.getDefault()

        try {
            val date = inputFormat.parse(data.timestamp)
            holder.timestamp.text = date?.let { outputFormat.format(it) } ?: data.timestamp
        } catch (e: Exception) {
            holder.timestamp.text = data.timestamp
        }

        holder.waterLevel.text = data.water_level_cm?.toString() ?: "N/A"
        holder.temperature.text = data.temperature_c?.toString() ?: "N/A"
        holder.turbidity.text = data.turbidity_ntu?.toString() ?: "N/A"
        holder.tds.text = data.tds_ppm?.toString() ?: "N/A"
        holder.rainfall.text = data.rainfall_value_raw?.toString() ?: "N/A"

        holder.waterLevel.visibility = if (visibleColumns[0]) View.VISIBLE else View.GONE
        holder.temperature.visibility = if (visibleColumns[1]) View.VISIBLE else View.GONE
        holder.turbidity.visibility = if (visibleColumns[2]) View.VISIBLE else View.GONE
        holder.tds.visibility = if (visibleColumns[3]) View.VISIBLE else View.GONE
        holder.rainfall.visibility = if (visibleColumns[4]) View.VISIBLE else View.GONE
    }

    override fun getItemCount() = historyData.size

    fun updateData(newData: List<SensorData>) {
        this.historyData = newData
        notifyDataSetChanged()
    }

    fun setVisibleColumns(newVisibleColumns: BooleanArray) {
        this.visibleColumns = newVisibleColumns
        notifyDataSetChanged()
    }

    fun getCurrentData(): List<SensorData> = historyData
}