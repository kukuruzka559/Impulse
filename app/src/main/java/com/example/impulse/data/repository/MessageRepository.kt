package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.remote.dto.MessageRequestDto
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Message
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MessageRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val gson: Gson
) {
    fun observeMessages(chatId: Long): Flow<List<Message>> = local.messages.observe(chatId)
        .map { items -> items.map { it.toDomain() } }

    fun searchMessages(query: String): Flow<List<Message>> = local.messages.observeAll()
        .map { items -> items.asSequence().map { it.toDomain() }.filter { it.content.contains(query, ignoreCase = true) }.toList() }

    suspend fun refreshHistory(chatId: Long) {
        val response = apiRequest(gson) { remote.messages.history(chatId) }
        val entities = response.content.orEmpty().map { it.toEntity(chatId) }
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.senderId })
            local.messages.upsert(entities)
        }
    }

    suspend fun send(chatId: Long, content: String): Message {
        val text = content.trim()
        require(text.isNotEmpty()) { "Введите текст сообщения" }
        val entity = apiRequest(gson) { remote.messages.send(chatId, MessageRequestDto(content = text)) }.toEntity(chatId)
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.senderId))
            local.messages.upsert(entity)
        }
        return entity.toDomain()
    }

    suspend fun delete(messageId: Long) {
        apiRequest(gson) { remote.messages.delete(messageId) }
        local.messages.delete(messageId)
    }
}
