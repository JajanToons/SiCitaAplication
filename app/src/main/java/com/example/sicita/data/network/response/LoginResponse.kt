package com.example.sicita.data.network.response

import com.example.sicita.data.models.User

data class LoginResponse(
    val user: User,
    val token: String
)