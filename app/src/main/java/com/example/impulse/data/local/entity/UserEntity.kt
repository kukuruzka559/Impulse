package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users", indices = [Index("phone")])
data class UserEntity(
    @PrimaryKey val id: Long,
    val firstName: String,
    val lastName: String,
    val phone: String?,
    val email: String?,
    val avatarUrl: String?,
    val description: String?,
    val followersCount: Int = 0,
    val followingCount: Int = 0
)
