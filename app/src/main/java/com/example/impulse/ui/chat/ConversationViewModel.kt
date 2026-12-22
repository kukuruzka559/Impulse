package com.example.impulse.ui.chat

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Message
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.User
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import okhttp3.MultipartBody

class ConversationViewModel(application: Application) : AppViewModel(application) {
    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L
    private val _messages = MutableStateFlow<ScreenState<List<Message>>>(ScreenState.Loading)
    val messages: StateFlow<ScreenState<List<Message>>> = _messages
    private val _sendState = MutableStateFlow<ScreenState<Message>>(ScreenState.Empty)
    val sendState: StateFlow<ScreenState<Message>> = _sendState
    private val _chat = MutableStateFlow<Chat?>(null)
    val chat: StateFlow<Chat?> = _chat
    private var observation: Job? = null
    private var chatId: Long? = null

    fun loadChat(id: Long) {
        if (chatId == id) {
            refresh()
            return
        }
        chatId = id
        observation?.cancel()
        observation = viewModelScope.launch {
            container.messageRepository.observeMessages(id).collect { items ->
                _messages.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
        viewModelScope.launch { _chat.value = resolveChat(id) }
        refresh()
    }

    suspend fun resolveChat(id: Long): Chat? {
        container.chatRepository.observeChats().first().firstOrNull { it.id == id }?.let { return it }
        runCatching { container.chatRepository.refreshChats() }
        return container.chatRepository.observeChats().first().firstOrNull { it.id == id }
    }

    fun refresh() {
        val id = chatId ?: return
        viewModelScope.launch {
            runCatching { container.messageRepository.refreshHistory(id) }
                .onFailure { _messages.value = ScreenState.Error(it.userMessage(), _messages.value.dataOrNull()) }
        }
    }

    fun send(content: String) {
        val id = chatId ?: return
        _sendState.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.messageRepository.send(id, content) }
                .onSuccess { _sendState.value = ScreenState.Success(it) }
                .onFailure { _sendState.value = ScreenState.Error(it.userMessage()) }
        }
    }

    suspend fun participants(chat: Chat): List<User> = coroutineScope {
        chat.memberIds.distinct().map { userId ->
            async {
                val user = try {
                    container.userRepository.getUser(userId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    container.userRepository.observeUser(userId).first()
                }
                user ?: User(
                    id = userId,
                    firstName = "Пользователь",
                    lastName = userId.toString(),
                    phoneNumber = null
                )
            }
        }.awaitAll()
    }

    suspend fun addGroupMember(id: Long, userId: Long) {
        container.chatRepository.addMember(id, userId)
        _chat.value = resolveChat(id)
    }

    suspend fun removeGroupMember(id: Long, userId: Long) {
        container.chatRepository.removeMember(id, userId)
        _chat.value = resolveChat(id)
    }

    suspend fun updateGroupImage(id: Long, image: MultipartBody.Part) {
        container.chatRepository.uploadGroupImage(id, image)
        _chat.value = resolveChat(id)
    }

    suspend fun updateGroupTitle(id: Long, title: String) {
        container.chatRepository.updateGroupTitle(id, title)
        _chat.value = resolveChat(id)
    }
}
