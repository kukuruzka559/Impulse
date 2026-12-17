package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "comments",
    foreignKeys = [
        ForeignKey(entity = NewsEntity::class, parentColumns = ["id"], childColumns = ["newsId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["authorId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("newsId"), Index("authorId"), Index("createdAtMillis")]
)
data class CommentEntity(
    @PrimaryKey val id: Long,
    val content: String,
    val createdAtMillis: Long,
    val authorId: Long?,
    val newsId: Long
)
