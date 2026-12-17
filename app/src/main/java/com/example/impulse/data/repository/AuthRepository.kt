package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.remote.dto.LoginRequestDto
import com.example.impulse.data.remote.dto.RegisterRequestDto
import com.example.impulse.data.remote.network.ApiError
import com.example.impulse.data.remote.network.PersistentCookieJar
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.data.settings.AppSettingsStore
import com.example.impulse.domain.model.User
import okhttp3.MultipartBody
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

class AuthRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val settings: AppSettingsStore,
    private val cookieJar: PersistentCookieJar,
    private val gson: Gson
) {
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    suspend fun login(phone: String, password: String): User =
        persist(apiRequest(gson) { remote.auth.login(LoginRequestDto(phone, password)) })

    suspend fun register(request: RegisterRequestDto): User =
        persist(apiRequest(gson) { remote.auth.register(request) })

    suspend fun uploadAvatar(file: MultipartBody.Part): User =
        persist(apiRequest(gson) { remote.users.uploadAvatar(file) })

    suspend fun restoreSession(): User? {
        val savedId = settings.currentUserId.first()
        val cached = savedId?.let { local.users.get(it)?.toDomain() }
        if (cached != null) _currentUser.value = cached

        return try {
            persist(apiRequest(gson) { remote.auth.me() })
        } catch (error: ApiError) {
            if (error.statusCode == 401) onSessionExpired()
            if (error.statusCode == null && cached != null) cached else throw error
        }
    }

    suspend fun logout() {
        try {
            apiRequest(gson) { remote.auth.logout() }
        } finally {
            cookieJar.clear()
            settings.setCurrentUserId(null)
            _currentUser.value = null
        }
    }

    suspend fun onSessionExpired() {
        settings.setCurrentUserId(null)
        _currentUser.value = null
    }

    private suspend fun persist(dto: com.example.impulse.data.remote.dto.UserDto): User {
        val entity = dto.toEntity()
        local.database.withTransaction { local.users.upsert(entity) }
        settings.setCurrentUserId(entity.id)
        return entity.toDomain().also { _currentUser.value = it }
    }
}
