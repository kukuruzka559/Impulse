package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "news",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["authorId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("authorId"), Index("createdAtMillis")]
)
data class NewsEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val content: String,
    val imageUrl: String?,
    val createdAtMillis: Long,
    val authorId: Long?,
    val likesCount: Int,
    val commentsCount: Int
)
