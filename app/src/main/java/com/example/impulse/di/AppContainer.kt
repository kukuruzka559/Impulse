package com.example.impulse.di

import android.content.Context
import androidx.room.Room
import com.example.impulse.data.local.database.ImpulseDatabase
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.remote.network.NetworkModule
import com.example.impulse.data.remote.network.PersistentCookieJar
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.data.repository.AuthRepository
import com.example.impulse.data.repository.CalendarRepository
import com.example.impulse.data.repository.ChatRepository
import com.example.impulse.data.repository.EventRepository
import com.example.impulse.data.repository.MessageRepository
import com.example.impulse.data.repository.NewsRepository
import com.example.impulse.data.repository.UserRepository
import com.example.impulse.data.settings.AppSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settings = AppSettingsStore(appContext)
    val cookieJar = PersistentCookieJar(appContext)
    val network = NetworkModule(appContext, cookieJar, settings)
    val geocoderApi = network.geocoderApi
    val remote = ImpulseRemoteDataSource(
        auth = network.authApi,
        users = network.userApi,
        events = network.eventApi,
        calendar = network.calendarApi,
        news = network.newsApi,
        chats = network.chatApi,
        messages = network.messageApi
    )
    val database: ImpulseDatabase = Room.databaseBuilder(appContext, ImpulseDatabase::class.java, "impulse.db").build()
    val local = ImpulseLocalDataSource(database)

    val authRepository = AuthRepository(remote, local, settings, cookieJar, network.gson)
    val userRepository = UserRepository(remote, local, settings, network.gson)
    val eventRepository = EventRepository(remote, local, network.gson)
    val calendarRepository = CalendarRepository(remote, network.gson)
    val newsRepository = NewsRepository(remote, local, authRepository, network.gson)
    val chatRepository = ChatRepository(remote, local, authRepository, network.gson)
    val messageRepository = MessageRepository(remote, local, network.gson)

    init {
        appScope.launch {
            cookieJar.sessionExpired.collect { authRepository.onSessionExpired() }
        }
        appScope.launch {
            authRepository.currentUser.collect { user -> if (user == null) calendarRepository.clear() }
        }
    }
}
