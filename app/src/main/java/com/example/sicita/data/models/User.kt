package com.example.sicita.data.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class User(
    val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val is_active: Boolean,
) : Parcelable