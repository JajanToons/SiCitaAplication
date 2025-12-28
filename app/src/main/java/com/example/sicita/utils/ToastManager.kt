package com.example.sicita.utils

import android.content.Context
import android.widget.Toast
import java.util.LinkedList
import java.util.Queue

/**
 * Sebuah object singleton untuk mengelola tampilan Toast di seluruh aplikasi.
 * Tujuannya adalah untuk membatasi jumlah Toast yang bisa tampil bersamaan
 * agar tidak menumpuk dan mengganggu pengguna.
 */
object ToastManager {

    // Kita menggunakan Queue (antrean) untuk menyimpan referensi Toast yang aktif.
    // Antrean memastikan kita bisa dengan mudah menemukan dan menghapus Toast yang paling lama (First-In, First-Out).
    private val toastQueue: Queue<Toast> = LinkedList()

    // Batas maksimal Toast yang boleh tampil di layar.
    private const val MAX_TOASTS = 1

    /**
     * Menampilkan Toast baru dan mengelola antrean.
     *
     * @param context Context aplikasi.
     * @param message Pesan yang ingin ditampilkan.
     * @param duration Durasi Toast (default: Toast.LENGTH_SHORT).
     */
    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        // Cek jika antrean sudah mencapai batas maksimal.
        if (toastQueue.size >= MAX_TOASTS) {
            // Ambil Toast paling lama dari kepala antrean. poll() mengambil sekaligus menghapus.
            val oldestToast = toastQueue.poll()
            // Batalkan (hilangkan) Toast yang paling lama tersebut dari layar.
            oldestToast?.cancel()
        }

        // Buat instance Toast yang baru.
        val newToast = Toast.makeText(context, message, duration)

        // Tambahkan Toast baru ke dalam antrean kita. offer() menambahkan ke akhir antrean.
        toastQueue.offer(newToast)

        // Tampilkan Toast baru ke layar.
        newToast.show()
    }
}