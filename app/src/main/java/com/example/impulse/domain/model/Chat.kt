package com.example.impulse.domain.model

data class Chat(
    val id: Long,
    val title: String,
    val lastMessage: String,
    val date: String,
    val type: String,
    val memberIds: List<Long> = emptyList(),
    val avatarUrl: String? = null,
    val creatorId: Long? = null,
    val isSelfChat: Boolean = false
)
