package com.example.sicita.data.network.request

data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
)