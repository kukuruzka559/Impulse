package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.EventCreationResult
import com.google.gson.Gson
import okhttp3.MultipartBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class EventRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val gson: Gson
) {
    fun observeEvents(): Flow<List<Event>> = combine(local.events.observeAll(), local.users.observeAll()) { events, users ->
        val usersById = users.associateBy { it.id }
        events.map { event ->
            val author = event.authorId?.let { usersById[it] }
            event.toDomain(author?.let { "${it.firstName} ${it.lastName}".trim() }, author?.avatarUrl)
        }
    }

    fun observeByAuthor(authorId: Long): Flow<List<Event>> = combine(local.events.observeByAuthor(authorId), local.users.observeAll()) { events, users ->
        val author = users.firstOrNull { it.id == authorId }
        events.map { it.toDomain(author?.let { "${it.firstName} ${it.lastName}".trim() }, author?.avatarUrl) }
    }

    suspend fun refreshEvents() {
        val response = apiRequest(gson) { remote.events.list() }
        val entities = response.content.orEmpty().map { it.toEntity() }
        refreshAuthorProfiles(entities.mapNotNull { it.authorId })
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            local.events.clear()
            local.events.upsert(entities)
        }
    }

    suspend fun refreshAuthored(authorId: Long) {
        val response = apiRequest(gson) { remote.events.authored(authorId) }
        val entities = response.content.orEmpty().map { it.toEntity() }
        refreshAuthorProfiles(entities.mapNotNull { it.authorId })
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            local.events.upsert(entities)
        }
    }

    suspend fun refreshJoined(userId: Long): Set<Long> {
        val response = apiRequest(gson) { remote.events.joined(userId) }
        val entities = response.content.orEmpty().map { it.toEntity() }
        refreshAuthorProfiles(entities.mapNotNull { it.authorId })
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            local.events.upsert(entities)
        }
        return entities.mapNotNull { it.id }.toSet()
    }

    suspend fun refreshCalendarEvents(userId: Long): List<Event> {
        val joined = apiRequest(gson) { remote.events.joined(userId) }.content.orEmpty()
        val authored = apiRequest(gson) { remote.events.authored(userId) }.content.orEmpty()
        val entities = (joined + authored)
            .distinctBy { it.id }
            .map { it.toEntity() }
        val authorIds = entities.mapNotNull { it.authorId }

        refreshAuthorProfiles(authorIds)
        local.database.withTransaction {
            local.ensureUsers(authorIds)
            local.events.upsert(entities)
        }

        val authorsById = authorIds.distinct()
            .takeIf { it.isNotEmpty() }
            ?.let { local.users.get(it) }
            .orEmpty()
            .associateBy { it.id }
        return entities.map { event ->
            val author = event.authorId?.let(authorsById::get)
            event.toDomain(
                author?.let { "${it.firstName} ${it.lastName}".trim() },
                author?.avatarUrl
            )
        }
    }

    suspend fun create(request: EventRequestDto, coverFile: MultipartBody.Part? = null): EventCreationResult {
        var entity = apiRequest(gson) { remote.events.create(request) }.toEntity()
        refreshAuthorProfiles(listOfNotNull(entity.authorId))
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.authorId))
            local.events.upsert(entity)
        }
        var coverUploadError: String? = null
        if (coverFile != null) {
            try {
                entity = apiRequest(gson) { remote.events.uploadCover(entity.id, coverFile) }.toEntity()
                local.database.withTransaction {
                    local.ensureUsers(listOfNotNull(entity.authorId))
                    local.events.upsert(entity)
                }
            } catch (error: com.example.impulse.data.remote.network.ApiError) {
                coverUploadError = error.message
            }
        }
        return EventCreationResult(entity.toDomain(local.userName(entity.authorId)), coverUploadError)
    }

    suspend fun update(id: Long, request: EventRequestDto, coverFile: MultipartBody.Part? = null): Event {
        var entity = apiRequest(gson) { remote.events.update(id, request) }.toEntity()
        if (coverFile != null) entity = apiRequest(gson) { remote.events.uploadCover(id, coverFile) }.toEntity()
        refreshAuthorProfiles(listOfNotNull(entity.authorId))
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.authorId))
            local.events.upsert(entity)
        }
        return entity.toDomain(local.userName(entity.authorId))
    }

    suspend fun delete(id: Long) {
        apiRequest(gson) { remote.events.delete(id) }
        local.events.delete(id)
    }

    suspend fun join(id: Long) {
        apiRequest(gson) { remote.events.join(id) }
        local.events.get(id)?.let { local.events.upsert(it.copy(participantCount = it.participantCount + 1)) }
    }

    suspend fun leave(id: Long) {
        apiRequest(gson) { remote.events.leave(id) }
        local.events.get(id)?.let { local.events.upsert(it.copy(participantCount = (it.participantCount - 1).coerceAtLeast(0))) }
    }

    private suspend fun refreshAuthorProfiles(authorIds: Collection<Long>) {
        authorIds.distinct().forEach { id ->
            if (!local.users.get(id)?.firstName.isNullOrBlank()) return@forEach
            runCatching { apiRequest(gson) { remote.users.get(id) }.toEntity() }
                .getOrNull()
                ?.let { local.users.upsert(it) }
        }
    }
}
