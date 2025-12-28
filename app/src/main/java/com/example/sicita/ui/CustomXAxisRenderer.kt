package com.example.sicita.ui

import android.graphics.Canvas
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.renderer.XAxisRenderer
import com.github.mikephil.charting.utils.MPPointF
import com.github.mikephil.charting.utils.Transformer
import com.github.mikephil.charting.utils.Utils
import com.github.mikephil.charting.utils.ViewPortHandler

class CustomXAxisRenderer(viewPortHandler: ViewPortHandler, xAxis: XAxis, trans: Transformer) :
    XAxisRenderer(viewPortHandler, xAxis, trans) {

    override fun drawLabel(
        c: Canvas,
        formattedLabel: String,
        x: Float,
        y: Float,
        anchor: MPPointF,
        angleDegrees: Float
    ) {
        val lines = formattedLabel.split("\n")

        if (lines.size > 1) {
            val firstLine = lines[0]
            val secondLine = lines[1]
            val firstLineHeight = Utils.calcTextHeight(mAxisLabelPaint, firstLine)

            // Tambahkan jarak vertikal ekstra (misalnya 5f piksel)
            val yOffset = 5f

            // Gambar baris pertama (tanggal)
            Utils.drawXAxisValue(c, firstLine, x, y, mAxisLabelPaint, anchor, angleDegrees)
            // Gambar baris kedua (jam) di bawah baris pertama dengan jarak tambahan
            Utils.drawXAxisValue(c, secondLine, x, y + firstLineHeight + yOffset, mAxisLabelPaint, anchor, angleDegrees)
        } else {
            // Jika hanya satu baris, gambar seperti biasa
            super.drawLabel(c, formattedLabel, x, y, anchor, angleDegrees)
        }
    }
}