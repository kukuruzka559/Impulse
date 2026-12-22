package com.example.impulse.domain.model

data class Contact(
    val id: Long,
    val name: String,
    val status: String,
    val initials: String,
    val avatarUrl: String? = null
)
