package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.EventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY startAtMillis") fun observeAll(): Flow<List<EventEntity>>
    @Query("SELECT * FROM events WHERE authorId = :authorId ORDER BY startAtMillis") fun observeByAuthor(authorId: Long): Flow<List<EventEntity>>
    @Query("SELECT * FROM events WHERE id = :id") suspend fun get(id: Long): EventEntity?
    @Upsert suspend fun upsert(items: List<EventEntity>)
    @Upsert suspend fun upsert(item: EventEntity)
    @Query("DELETE FROM events") suspend fun clear()
    @Query("DELETE FROM events WHERE id = :id") suspend fun delete(id: Long)
}
