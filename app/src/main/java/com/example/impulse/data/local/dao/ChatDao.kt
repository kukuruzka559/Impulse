package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.impulse.data.local.entity.ChatEntity
import com.example.impulse.data.local.entity.ChatParticipantEntity
import kotlinx.coroutines.flow.Flow

data class ChatWithParticipants(
    @Embedded val chat: ChatEntity,
    @Relation(parentColumn = "id", entityColumn = "chatId") val participants: List<ChatParticipantEntity>
)

@Dao
interface ChatDao {
    @Transaction @Query("SELECT * FROM chats ORDER BY createdAtMillis DESC") fun observeAll(): Flow<List<ChatWithParticipants>>
    @Query("SELECT * FROM chats WHERE id = :id") suspend fun get(id: Long): ChatEntity?
    @Query("DELETE FROM chats WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM chats WHERE id NOT IN (:chatIds)") suspend fun deleteExcept(chatIds: List<Long>)
    @Upsert suspend fun upsert(items: List<ChatEntity>)
    @Upsert suspend fun upsert(item: ChatEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertParticipants(items: List<ChatParticipantEntity>)
    @Query("SELECT * FROM chat_participants WHERE chatId = :chatId") suspend fun participants(chatId: Long): List<ChatParticipantEntity>
    @Query("DELETE FROM chats") suspend fun clear()
    @Query("DELETE FROM chat_participants WHERE chatId = :chatId") suspend fun clearParticipants(chatId: Long)
}
