package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.dao.ChatWithParticipants
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.mapper.toParticipants
import com.example.impulse.data.remote.dto.ChatRequestDto
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Chat
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ChatRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val auth: AuthRepository,
    private val gson: Gson
) {
    fun observeChats(): Flow<List<Chat>> = combine(local.chats.observeAll(), local.users.observeAll(), auth.currentUser) { chats, users, currentUser ->
        val usersById = users.associateBy { it.id }
        chats.map { chat ->
            chat.toDomain(
                titleOverride = displayTitle(chat, usersById, currentUser?.id),
                lastMessage = ""
            )
        }
    }

    suspend fun refreshChats() {
        val response = apiRequest(gson) { remote.chats.list() }
        saveChats(response.map { it.toEntity() }, response.flatMap { it.toParticipants() })
    }

    suspend fun createPrivateChat(userId: Long): Chat {
        val response = apiRequest(gson) { remote.chats.privateChat(userId) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
        return response.toDomain(titleOverride = local.userName(userId))
    }

    suspend fun createGroup(title: String, description: String, memberIds: List<Long>): Chat {
        val response = apiRequest(gson) {
            remote.chats.createGroup(ChatRequestDto(title = title, description = description, memberIds = memberIds.distinct()))
        }
        saveChats(listOf(response.toEntity()), response.toParticipants())
        return response.toDomain(titleOverride = response.title ?: title)
    }

    suspend fun addMember(chatId: Long, userId: Long) {
        apiRequest(gson) { remote.chats.addMember(chatId, userId) }
        refreshChat(chatId)
    }

    suspend fun removeMember(chatId: Long, userId: Long) {
        apiRequest(gson) { remote.chats.removeMember(chatId, userId) }
        refreshChat(chatId)
    }

    suspend fun leave(chatId: Long) {
        apiRequest(gson) { remote.chats.leave(chatId) }
        local.chats.delete(chatId)
    }

    private suspend fun refreshChat(chatId: Long) {
        val response = apiRequest(gson) { remote.chats.get(chatId) }
        saveChats(listOf(response.toEntity()), response.toParticipants())
    }

    private suspend fun saveChats(items: List<com.example.impulse.data.local.entity.ChatEntity>, members: List<com.example.impulse.data.local.entity.ChatParticipantEntity>) {
        local.database.withTransaction {
            local.ensureUsers(items.mapNotNull { it.creatorId } + members.map { it.userId })
            items.forEach { local.chats.clearParticipants(it.id) }
            local.chats.upsert(items)
            if (members.isNotEmpty()) local.chats.upsertParticipants(members)
        }
    }

    private fun displayTitle(chat: ChatWithParticipants, users: Map<Long, com.example.impulse.data.local.entity.UserEntity>, currentUserId: Long?): String? {
        if (!chat.chat.title.isNullOrBlank()) return chat.chat.title
        if (chat.chat.type == "GROUP") return "Группа"
        val other = chat.participants.firstOrNull { it.userId != currentUserId }?.userId
        return other?.let { otherId -> users[otherId]?.let { user -> "${user.firstName} ${user.lastName}".trim().ifBlank { "Пользователь $otherId" } } }
    }
}
