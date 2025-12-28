package com.example.sicita.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.sicita.data.models.User

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val is_active: Boolean
)

// ▼▼▼ FUNGSI INI DIPERBAIKI ▼▼▼
fun UserEntity.toModel(): User {
    return User(
        id = this.id,
        username = this.username,
        email = this.email,
        role = this.role,
        is_active = this.is_active,
    )
}