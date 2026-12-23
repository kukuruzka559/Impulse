package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.dao.ChatWithParticipants
import com.example.impulse.data.local.entity.UserEntity
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.mapper.toParticipants
import com.example.impulse.data.remote.dto.ChatRequestDto
import com.example.impulse.data.remote.dto.ChatUpdateRequestDto
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.GroupCreationResult
import com.google.gson.Gson
import okhttp3.MultipartBody
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ChatRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val auth: AuthRepository,
    private val gson: Gson
) {
    private val selfChatMutex = Mutex()

    fun observeChats(): Flow<List<Chat>> = combine(
        local.chats.observeAll(),
        local.users.observeAll(),
        local.messages.observeLatestPerChat(),
        auth.currentUser
    ) { chats, users, latestMessages, currentUser ->
        val usersById = users.associateBy { it.id }
        val latestByChatId = latestMessages.associateBy { it.chatId }
        chats.map { chat ->
            val isSelfChat = isSelfChat(chat, currentUser?.id)
            chat.toDomain(
                titleOverride = if (isSelfChat) "Избранное" else displayTitle(chat, usersById, currentUser?.id),
                lastMessage = latestByChatId[chat.chat.id]?.let { message ->
                    message.content?.takeIf(String::isNotBlank) ?: message.attachmentUrl.orEmpty()
                }.orEmpty(),
                avatarUrlOverride = if (isSelfChat) null else displayAvatarUrl(chat, usersById, currentUser?.id)
            ).copy(isSelfChat = isSelfChat)
        }
    }

    suspend fun refreshChats() {
        val response = apiRequest(gson) { remote.chats.list() }
        val members = response.flatMap { it.toParticipants() }
        val currentUserId = auth.currentUser.value?.id
        val privateMemberIds = response.asSequence()
            .filter { it.type == "PRIVATE" }
            .flatMap { it.memberIds.orEmpty().asSequence() }
            .filter { it != currentUserId }
            .distinct()
            .toList()
        val cachedUsers = if (privateMemberIds.isEmpty()) {
            emptyMap()
        } else {
            local.users.get(privateMemberIds).associateBy { it.id }
        }
        val missingProfiles = privateMemberIds.filter { id ->
            val user = cachedUsers[id]
            user == null || (user.firstName.isBlank() && user.lastName.isBlank())
        }
        val profiles = coroutineScope {
            missingProfiles.map { id ->
                async {
                    try {
                        apiRequest(gson) { remote.users.get(id) }.toEntity()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
        saveChats(response.map { it.toEntity() }, members, profiles, replaceAll = true)
    }

    suspend fun createPrivateChat(userId: Long): Chat {
        val response = apiRequest(gson) { remote.chats.privateChat(userId) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
        val isSelfChat = userId == auth.currentUser.value?.id
        return response.toDomain(titleOverride = if (isSelfChat) "Избранное" else local.userName(userId))
            .copy(isSelfChat = isSelfChat)
    }

    suspend fun ensureSelfChat() {
        selfChatMutex.withLock {
            val userId = auth.currentUser.value?.id ?: return
            refreshChats()
            val hasSelfChat = observeChats().first().any { chat ->
                chat.type == "PRIVATE" && chat.memberIds.isNotEmpty() && chat.memberIds.all { it == userId }
            }
            if (!hasSelfChat) createPrivateChat(userId)
        }
    }

    suspend fun createGroup(
        title: String,
        description: String,
        memberIds: List<Long>,
        groupImage: MultipartBody.Part? = null
    ): GroupCreationResult {
        var response = apiRequest(gson) {
            remote.chats.createGroup(ChatRequestDto(title = title, description = description, memberIds = memberIds.distinct()))
        }
        saveChats(listOf(response.toEntity()), response.toParticipants())

        var imageUploadError: String? = null
        if (groupImage != null) {
            val chatId = response.id
            if (chatId == null) {
                imageUploadError = "Не удалось определить созданную группу"
            } else {
                try {
                    response = apiRequest(gson) { remote.chats.uploadImage(chatId, groupImage) }
                    saveChats(listOf(response.toEntity()), response.toParticipants())
                } catch (error: com.example.impulse.data.remote.network.ApiError) {
                    imageUploadError = error.message
                }
            }
        }

        return GroupCreationResult(
            chat = response.toDomain(titleOverride = response.title ?: title),
            imageUploadError = imageUploadError
        )
    }

    suspend fun updateGroupTitle(chatId: Long, title: String) {
        val response = apiRequest(gson) { remote.chats.updateGroup(chatId, ChatUpdateRequestDto(title.trim())) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
    }

    suspend fun addMember(chatId: Long, userId: Long) {
        apiRequest(gson) { remote.chats.addMember(chatId, userId) }
        refreshChat(chatId)
    }

    suspend fun removeMember(chatId: Long, userId: Long) {
        apiRequest(gson) { remote.chats.removeMember(chatId, userId) }
        refreshChat(chatId)
    }

    suspend fun uploadGroupImage(chatId: Long, file: MultipartBody.Part) {
        val response = apiRequest(gson) { remote.chats.uploadImage(chatId, file) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
    }

    @Suppress("unused") // Операция репозитория пригодится экрану выхода из группы.
    suspend fun leave(chatId: Long) {
        apiRequest(gson) { remote.chats.leave(chatId) }
        local.chats.delete(chatId)
    }

    private suspend fun refreshChat(chatId: Long) {
        val response = apiRequest(gson) { remote.chats.get(chatId) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
    }

    private suspend fun saveChats(
        items: List<com.example.impulse.data.local.entity.ChatEntity>,
        members: List<com.example.impulse.data.local.entity.ChatParticipantEntity>,
        profiles: List<UserEntity> = emptyList(),
        replaceAll: Boolean = false
    ) {
        local.database.withTransaction {
            local.ensureUsers(items.mapNotNull { it.creatorId } + members.map { it.userId })
            if (profiles.isNotEmpty()) local.users.upsert(profiles)
            if (replaceAll) {
                if (items.isEmpty()) local.chats.clear()
                else local.chats.deleteExcept(items.map { it.id })
            }
            items.forEach { local.chats.clearParticipants(it.id) }
            local.chats.upsert(items)
            if (members.isNotEmpty()) local.chats.upsertParticipants(members)
        }
    }

    private fun displayTitle(chat: ChatWithParticipants, users: Map<Long, UserEntity>, currentUserId: Long?): String? {
        if (!chat.chat.title.isNullOrBlank()) return chat.chat.title
        if (chat.chat.type == "GROUP") return "Группа"
        val other = chat.participants.firstOrNull { it.userId != currentUserId }?.userId
        return other?.let { otherId -> users[otherId]?.let { user -> "${user.firstName} ${user.lastName}".trim().ifBlank { "Пользователь $otherId" } } }
    }

    private fun isSelfChat(chat: ChatWithParticipants, currentUserId: Long?): Boolean =
        chat.chat.type == "PRIVATE" && currentUserId != null && chat.participants.isNotEmpty() &&
            chat.participants.all { it.userId == currentUserId }

    private fun displayAvatarUrl(
        chat: ChatWithParticipants,
        users: Map<Long, UserEntity>,
        currentUserId: Long?
    ): String? {
        if (chat.chat.type == "GROUP") return chat.chat.imageUrl
        val otherId = chat.participants.firstOrNull { it.userId != currentUserId }?.userId
            ?: chat.participants.firstOrNull()?.userId
        return otherId?.let { users[it]?.avatarUrl } ?: chat.chat.imageUrl
    }
}
