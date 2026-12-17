package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAtMillis") fun observe(chatId: Long): Flow<List<MessageEntity>>
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY createdAtMillis DESC LIMIT 1") suspend fun latest(chatId: Long): MessageEntity?
    @Upsert suspend fun upsert(items: List<MessageEntity>)
    @Upsert suspend fun upsert(item: MessageEntity)
    @Query("DELETE FROM messages WHERE chatId = :chatId") suspend fun clearForChat(chatId: Long)
    @Query("DELETE FROM messages WHERE id = :id") suspend fun delete(id: Long)
}
