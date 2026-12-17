package com.example.impulse.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.impulse.data.local.dao.ChatDao
import com.example.impulse.data.local.dao.CommentDao
import com.example.impulse.data.local.dao.EventDao
import com.example.impulse.data.local.dao.LikeDao
import com.example.impulse.data.local.dao.MessageDao
import com.example.impulse.data.local.dao.NewsDao
import com.example.impulse.data.local.dao.UserDao
import com.example.impulse.data.local.entity.ChatEntity
import com.example.impulse.data.local.entity.ChatParticipantEntity
import com.example.impulse.data.local.entity.CommentEntity
import com.example.impulse.data.local.entity.EventEntity
import com.example.impulse.data.local.entity.LikeEntity
import com.example.impulse.data.local.entity.MessageEntity
import com.example.impulse.data.local.entity.NewsEntity
import com.example.impulse.data.local.entity.UserEntity

@Database(
    entities = [
        UserEntity::class,
        EventEntity::class,
        NewsEntity::class,
        CommentEntity::class,
        LikeEntity::class,
        ChatEntity::class,
        ChatParticipantEntity::class,
        MessageEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class ImpulseDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun eventDao(): EventDao
    abstract fun newsDao(): NewsDao
    abstract fun commentDao(): CommentDao
    abstract fun likeDao(): LikeDao
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
}
