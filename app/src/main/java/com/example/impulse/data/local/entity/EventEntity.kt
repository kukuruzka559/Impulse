package com.example.impulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "events",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["authorId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("authorId"), Index("startAtMillis")]
)
data class EventEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val description: String,
    val authorId: Long?,
    val startAtMillis: Long,
    val endAtMillis: Long?,
    val address: String?,
    val latitude: Double?,
    val longitude: Double?,
    val imageUrl: String?,
    val visibility: String,
    val participantCount: Int
)
