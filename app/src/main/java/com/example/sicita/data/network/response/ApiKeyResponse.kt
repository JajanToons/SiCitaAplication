package com.example.sicita.data.network.response

import com.google.gson.annotations.SerializedName

data class ApiKeyResponse(
    // Ubah "api_key" menjadi "apiKey" agar cocok dengan response dari backend
    @SerializedName("apiKey")
    val apiKey: String
)