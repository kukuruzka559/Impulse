package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toContact
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.data.settings.AppSettingsStore
import com.example.impulse.domain.model.Contact
import com.example.impulse.domain.model.User
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class UserRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val settings: AppSettingsStore,
    private val gson: Gson
) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeMe(): Flow<User?> = settings.currentUserId.flatMapLatest { id ->
        if (id == null) emptyFlow() else local.users.observe(id).map { it?.toDomain() }
    }

    fun observeUser(id: Long): Flow<User?> = local.users.observe(id).map { it?.toDomain() }

    fun observeSearch(query: String): Flow<List<Contact>> = local.users.searchCached(query)
        .map { items -> items.filter { it.id != 0L }.map { it.toContact() } }

    suspend fun refreshSearch(query: String): List<Contact> {
        val page = apiRequest(gson) { remote.users.search(query = query) }
        val users = page.content.orEmpty().map { it.toEntity() }
        local.database.withTransaction { local.users.upsert(users) }
        return users.map { it.toContact() }
    }

    suspend fun getUser(id: Long): User {
        val cached = local.users.get(id)
        val dto = apiRequest(gson) { remote.users.get(id) }
        val entity = dto.toEntity().let { fresh ->
            if (cached != null) fresh.copy(followersCount = cached.followersCount, followingCount = cached.followingCount) else fresh
        }
        local.users.upsert(entity)
        return entity.toDomain()
    }

    suspend fun getProfile(id: Long): User = coroutineScope {
        val profile = async { apiRequest(gson) { remote.users.get(id) }.toEntity() }
        val followers = async { apiRequest(gson) { remote.users.followers(id) }.size }
        val following = async { apiRequest(gson) { remote.users.following(id) }.size }
        val entity = profile.await().copy(followersCount = followers.await(), followingCount = following.await())
        local.users.upsert(entity)
        entity.toDomain()
    }

    suspend fun followingIds(): Set<Long> {
        val currentId = settings.currentUserId.first() ?: error("Нет авторизованного пользователя")
        return apiRequest(gson) { remote.users.following(currentId) }.mapNotNull { it.id }.toSet()
    }

    suspend fun isFollowing(userId: Long): Boolean {
        val currentId = settings.currentUserId.first() ?: error("Нет авторизованного пользователя")
        return apiRequest(gson) { remote.users.following(currentId) }.any { it.id == userId }
    }

    suspend fun getFollowing(id: Long): List<User> = apiRequest(gson) { remote.users.following(id) }.map { it.toEntity().toDomain() }

    suspend fun getFollowers(id: Long): List<User> = apiRequest(gson) { remote.users.followers(id) }.map { it.toEntity().toDomain() }

    suspend fun refreshMe(): User = coroutineScope {
        val profileDeferred = async { apiRequest(gson) { remote.auth.me() } }
        val dto = profileDeferred.await()
        val raw = dto.toEntity()
        val followers = async { apiRequest(gson) { remote.users.followers(raw.id) }.size }
        val following = async { apiRequest(gson) { remote.users.following(raw.id) }.size }
        val entity = raw.copy(
            followersCount = followers.await(),
            followingCount = following.await()
        )
        local.database.withTransaction {
            local.users.upsert(entity)
        }
        entity.toDomain()
    }

    suspend fun updateMe(request: ProfileRequestDto): User {
        val id = settings.currentUserIdValue()
        val existing = local.users.get(id)
        val entity = apiRequest(gson) { remote.users.updateMe(request) }.toEntity().copy(
            followersCount = existing?.followersCount ?: 0,
            followingCount = existing?.followingCount ?: 0
        )
        local.users.upsert(entity)
        return entity.toDomain()
    }

    suspend fun follow(id: Long) {
        apiRequest(gson) { remote.users.follow(id) }
        adjustFollowerCount(id, 1)
        refreshMe()
    }

    suspend fun unfollow(id: Long) {
        apiRequest(gson) { remote.users.unfollow(id) }
        adjustFollowerCount(id, -1)
        refreshMe()
    }

    private suspend fun adjustFollowerCount(id: Long, delta: Int) {
        val user = local.users.get(id) ?: return
        local.users.upsert(user.copy(followersCount = (user.followersCount + delta).coerceAtLeast(0)))
    }

    private suspend fun AppSettingsStore.currentUserIdValue(): Long =
        currentUserId.first() ?: error("Нет авторизованного пользователя")
}
