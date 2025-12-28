package com.example.sicita.utils

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

/**
 * Menerapkan animasi klik (tekan dan lepas) pada View mana pun.
 *
 * @param view View yang akan diberi animasi.
 */
@SuppressLint("ClickableViewAccessibility")
fun setupButtonAnimation(view: View) {
    // Interpolator untuk membuat animasi terasa lebih alami
    val interpolator = AccelerateDecelerateInterpolator()

    view.setOnTouchListener { _, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                // Saat tombol ditekan, kecilkan ukurannya
                view.animate()
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .setDuration(100)
                    .setInterpolator(interpolator)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                // Saat tombol dilepas atau sentuhan dibatalkan, kembalikan ke ukuran normal
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(150)
                    .setInterpolator(interpolator)
                    .start()

                // Penting: Jalankan performClick() saat sentuhan dilepas (ACTION_UP)
                // Ini akan memicu OnClickListener yang sudah Anda atur sebelumnya.
                if (event.action == MotionEvent.ACTION_UP) {
                    view.performClick()
                }
            }
        }
        // Return true untuk menandakan bahwa kita telah menangani event sentuhan ini.
        true
    }
}