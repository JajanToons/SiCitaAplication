package com.example.sicita.data.network.request

data class LoginRequest(
    val emailOrUsername: String,
    val password: String
)