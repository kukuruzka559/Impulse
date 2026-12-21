package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.NewsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NewsDao {
    @Query("SELECT * FROM news ORDER BY createdAtMillis DESC") fun observeAll(): Flow<List<NewsEntity>>
    @Query("SELECT * FROM news WHERE authorId = :authorId ORDER BY createdAtMillis DESC") fun observeByAuthor(authorId: Long): Flow<List<NewsEntity>>
    @Query("SELECT * FROM news WHERE id = :id") suspend fun get(id: Long): NewsEntity?
    @Upsert suspend fun upsert(items: List<NewsEntity>)
    @Upsert suspend fun upsert(item: NewsEntity)
    @Query("DELETE FROM news") suspend fun clear()
    @Query("DELETE FROM news WHERE id NOT IN (:ids)") suspend fun deleteExcept(ids: List<Long>)
    @Query("DELETE FROM news WHERE id = :id") suspend fun delete(id: Long)
}
