package com.example.impulse.data.local.source

import com.example.impulse.data.local.database.ImpulseDatabase

class ImpulseLocalDataSource(database: ImpulseDatabase) {
    val users = database.userDao()
    val events = database.eventDao()
    val news = database.newsDao()
    val comments = database.commentDao()
    val likes = database.likeDao()
    val chats = database.chatDao()
    val messages = database.messageDao()
    val database = database
}
