package com.example.sicita.data.network

import android.content.Context
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val context: Context) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        // [BARU] Cek apakah request ini adalah untuk endpoint login atau register
        val isAuthRequest = request.url.encodedPath.endsWith("/api/auth/login") ||
                request.url.encodedPath.endsWith("/api/auth/register")

        // [PERUBAIKAN] Tambahkan kondisi '!isAuthRequest'
        // Logika logout hanya berjalan jika response 401 BUKAN dari halaman login/register.
        if (response.code == 401 && !isAuthRequest) {
            // Jika token kadaluwarsa di halaman lain, panggil SessionManager untuk logout
            SessionManager.logout(context, "Sesi Anda telah berakhir. Silakan login kembali.")
        }

        return response
    }
}