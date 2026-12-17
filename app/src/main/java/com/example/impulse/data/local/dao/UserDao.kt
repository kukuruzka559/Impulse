package com.example.impulse.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.impulse.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :id") fun observe(id: Long): Flow<UserEntity?>
    @Query("SELECT * FROM users") fun observeAll(): Flow<List<UserEntity>>
    @Query("SELECT * FROM users WHERE id = :id") suspend fun get(id: Long): UserEntity?
    @Query("SELECT * FROM users WHERE id IN (:ids)") suspend fun get(ids: List<Long>): List<UserEntity>
    @Query("SELECT * FROM users WHERE firstName LIKE '%' || :query || '%' OR lastName LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%' ORDER BY lastName, firstName")
    fun searchCached(query: String): Flow<List<UserEntity>>
    @Upsert suspend fun upsert(items: List<UserEntity>)
    @Upsert suspend fun upsert(item: UserEntity)
}
