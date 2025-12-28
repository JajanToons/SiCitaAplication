package com.example.sicita.data.network.request // Atau di data.network

import com.google.gson.annotations.SerializedName

data class CreateUserRequest(
    val username: String,
    val email: String,
    val password: String,
    val role: String,

    @SerializedName("is_active") // Sesuaikan nama field dengan API Anda
    val isActive: Boolean
)