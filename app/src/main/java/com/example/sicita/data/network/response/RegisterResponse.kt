package com.example.sicita.data.network.response

import com.example.sicita.data.models.User

data class RegisterResponse(
    val user: User,
    val message: String
)