package com.example.impulse.domain.model

data class Comment(
    val id: Long,
    val content: String,
    val createdAtMillis: Long,
    val authorId: Long,
    val newsId: Long,
    val authorName: String,
    val authorAvatarUrl: String? = null
)
