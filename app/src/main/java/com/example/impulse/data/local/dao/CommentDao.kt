package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.CommentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE newsId = :newsId ORDER BY createdAtMillis") fun observe(newsId: Long): Flow<List<CommentEntity>>
    @Upsert suspend fun upsert(items: List<CommentEntity>)
    @Upsert suspend fun upsert(item: CommentEntity)
    @Query("DELETE FROM comments WHERE newsId = :newsId") suspend fun clearForNews(newsId: Long)
    @Query("DELETE FROM comments WHERE id = :id") suspend fun delete(id: Long)
}
