package com.example.sicita.data.network

import android.util.Log
import io.socket.client.IO
import io.socket.client.Socket
import java.net.URISyntaxException

/**
 * Singleton object untuk mengelola koneksi Socket.IO ke server.
 * Ini memastikan hanya ada satu koneksi socket yang aktif di seluruh aplikasi.
 */
object SocketManager {

    private var mSocket: Socket? = null

    // PENTING: Ganti URL ini dengan alamat server backend Anda.
    // - Gunakan "http://10.0.2.2:5000" jika backend berjalan di laptop & aplikasi di Emulator Android.
    // - Gunakan IP asli laptop Anda (misal, "http://192.168.1.7:5000") jika aplikasi di HP fisik.
    // - Gunakan URL Heroku/hosting Anda jika backend sudah di-deploy.
    private const val SERVER_URL = "https://backend-sicita-production-d724.up.railway.app/" // URL dari ApiClient

    /**
     * Menginisialisasi dan mengembalikan instance socket.
     * Menggunakan @Synchronized untuk memastikan thread-safety saat membuat instance.
     *
     * @param token JWT token untuk otentikasi koneksi socket.
     * @return Instance Socket yang sudah dikonfigurasi.
     */
    @Synchronized
    fun getSocket(token: String): Socket {
        if (mSocket == null) {
            try {
                // Konfigurasi otentikasi menggunakan token JWT
                val opts = IO.Options().apply {
                    auth = mapOf("token" to token)
                    reconnection = true // Aktifkan rekoneksi otomatis
                }
                mSocket = IO.socket(SERVER_URL, opts)
            } catch (e: URISyntaxException) {
                Log.e("SocketManager", "URL Server tidak valid: ${e.message}")
                throw RuntimeException(e)
            }
        }
        return mSocket!!
    }

    /**
     * Membuka koneksi ke server jika belum terhubung.
     */
    @Synchronized
    fun establishConnection() {
        if (mSocket?.connected() == false) {
            Log.d("SocketManager", "Mencoba menghubungkan socket...")
            mSocket?.connect()
        } else {
            Log.d("SocketManager", "Socket sudah terhubung.")
        }
    }

    /**
     * Menutup koneksi dari server.
     */
    @Synchronized
    fun closeConnection() {
        mSocket?.disconnect()
        mSocket?.off() // Hapus semua listener
        mSocket = null
        Log.d("SocketManager", "Koneksi socket ditutup dan instance dihapus.")
    }
}