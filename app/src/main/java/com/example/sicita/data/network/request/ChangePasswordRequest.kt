package com.example.sicita.data.network.request

data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)