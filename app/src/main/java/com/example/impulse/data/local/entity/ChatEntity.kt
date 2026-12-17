package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chats",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["creatorId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("creatorId"), Index("type")]
)
data class ChatEntity(
    @PrimaryKey val id: Long,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val type: String,
    val createdAtMillis: Long,
    val creatorId: Long?
)
