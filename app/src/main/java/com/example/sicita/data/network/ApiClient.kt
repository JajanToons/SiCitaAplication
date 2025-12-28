package com.example.sicita.data.network

import android.content.Context
import com.example.sicita.data.network.ApiService
import com.google.gson.*
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit

class NaNAsNullAdapter : JsonDeserializer<Float?> {
    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Float? {
        return try {
            val value = json?.asFloat
            if (value == null || value.isNaN() || value.isInfinite()) null else value
        } catch (e: Exception) {
            null
        }
    }
}

class NaNAsNullDoubleAdapter : JsonDeserializer<Double?> {
    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Double? {
        return try {
            val value = json?.asDouble
            if (value == null || value.isNaN() || value.isInfinite()) null else value
        } catch (e: Exception) {
            null
        }
    }
}

object ApiClient {

    // ▼▼▼ PERUBAHAN UTAMA DI SINI ▼▼▼
    // Hapus duplikasi /api/ dari BASE_URL dan pastikan diakhiri dengan satu garis miring (/)
    private const val BASE_URL = "https://backend-sicita-production-d724.up.railway.app/"

    private lateinit var retrofit: Retrofit

    private val customGson: Gson = GsonBuilder()
        .registerTypeAdapter(Float::class.java, NaNAsNullAdapter())
        .registerTypeAdapter(Float::class.javaObjectType, NaNAsNullAdapter())
        .registerTypeAdapter(Double::class.java, NaNAsNullDoubleAdapter())
        .registerTypeAdapter(Double::class.javaObjectType, NaNAsNullDoubleAdapter())
        .create()

    val apiService: ApiService by lazy {
        if (!::retrofit.isInitialized) {
            throw IllegalStateException("ApiClient must be initialized by calling ApiClient.initialize(context) in your Application class.")
        }
        retrofit.create(ApiService::class.java)
    }

    fun initialize(context: Context) {
        if (::retrofit.isInitialized) {
            return
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val authInterceptor = AuthInterceptor(context.applicationContext)

        val httpClient = OkHttpClient.Builder()
            .addInterceptor(logging)
            .addInterceptor(authInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create(customGson))
            .client(httpClient)
            .build()
    }
}