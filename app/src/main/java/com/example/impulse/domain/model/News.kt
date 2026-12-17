
package com.example.impulse.domain.model

data class News(
    val id: Long,
    val title: String,
    val description: String,
    val author: String,
    val authorId: Long,
    val likes: Int,
    val commentsCount: Int = 0,
    val imageUrl: String? = null,
    val createdAtMillis: Long = 0L,
    val authorAvatarUrl: String? = null,
    val isLiked: Boolean = false
)
