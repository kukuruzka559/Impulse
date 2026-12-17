package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(entity = ChatEntity::class, parentColumns = ["id"], childColumns = ["chatId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["senderId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("chatId"), Index("senderId"), Index("createdAtMillis")]
)
data class MessageEntity(
    @PrimaryKey val id: Long,
    val content: String?,
    val attachmentUrl: String?,
    val createdAtMillis: Long,
    val chatId: Long,
    val senderId: Long?
)
