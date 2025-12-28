package com.example.sicita.data.network.request

import com.google.gson.annotations.SerializedName

data class UpdateUserRequest(
    val username: String,
    val email: String,
    val role: String,
    @SerializedName("is_active")
    val isActive: Boolean
)