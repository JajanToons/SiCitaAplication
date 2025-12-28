package com.example.sicita.ui

import android.content.Context
import android.widget.TextView
import com.example.sicita.R
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.MPPointF
import java.text.SimpleDateFormat
import java.util.*

class CustomMarkerView(
    context: Context,
    layoutResource: Int,
    private val timestamps: List<Long>,
    private val unit: String
) : MarkerView(context, layoutResource) {

    private val tvContent: TextView = findViewById(R.id.tvContent)
    private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    // Mengisi konten marker dengan data
    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e == null) {
            return
        }

        val index = e.x.toInt()
        if (index >= 0 && index < timestamps.size) {
            val timestamp = timestamps[index]
            val dateString = dateFormat.format(Date(timestamp))
            val value = e.y
            val valueString = String.format("%.2f", value)
            tvContent.text = "$dateString\n$valueString $unit"
        }

        super.refreshContent(e, highlight)
    }

    // Hanya menentukan posisi IDEAL marker: di tengah dan atas titik.
    // Biarkan library yang menangani sisanya.
    override fun getOffset(): MPPointF {
        return MPPointF(-(width / 2f), -height.toFloat() - 15f)
    }
}