package com.example.impulse.domain.model

data class Message(
    val id: Long,
    val content: String,
    val attachmentUrl: String?,
    val createdAtMillis: Long,
    val chatId: Long,
    val senderId: Long
)
