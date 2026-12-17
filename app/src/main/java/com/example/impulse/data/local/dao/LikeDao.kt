package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.LikeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LikeDao {
    @Query("SELECT * FROM likes") fun observeAll(): Flow<List<LikeEntity>>
    @Query("SELECT * FROM likes WHERE newsId = :newsId AND userId = :userId") suspend fun get(newsId: Long, userId: Long): LikeEntity?
    @Upsert suspend fun upsert(item: LikeEntity)
    @Query("DELETE FROM likes WHERE newsId = :newsId AND userId = :userId") suspend fun delete(newsId: Long, userId: Long)
}
