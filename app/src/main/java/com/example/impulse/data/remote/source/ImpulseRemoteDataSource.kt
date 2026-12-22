package com.example.impulse.data.remote.source

import com.example.impulse.data.remote.api.AuthApi
import com.example.impulse.data.remote.api.CalendarApi
import com.example.impulse.data.remote.api.ChatApi
import com.example.impulse.data.remote.api.EventApi
import com.example.impulse.data.remote.api.MessageApi
import com.example.impulse.data.remote.api.NewsApi
import com.example.impulse.data.remote.api.UserApi

class ImpulseRemoteDataSource(
    val auth: AuthApi,
    val users: UserApi,
    val events: EventApi,
    val calendar: CalendarApi,
    val news: NewsApi,
    val chats: ChatApi,
    val messages: MessageApi
)
