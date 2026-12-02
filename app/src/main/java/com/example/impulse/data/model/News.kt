
package com.example.impulse.data.model

data class News(
    val id: Long,
    val title: String,
    val description: String,
    val author: String,
    val authorId: Long,
    val likes: Int,
    val imageRes: Int
)
