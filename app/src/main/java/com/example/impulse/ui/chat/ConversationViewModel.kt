package com.example.impulse.ui.chat

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Message
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ConversationViewModel(application: Application) : AppViewModel(application) {
    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L
    private val _messages = MutableStateFlow<ScreenState<List<Message>>>(ScreenState.Loading)
    val messages: StateFlow<ScreenState<List<Message>>> = _messages
    private val _sendState = MutableStateFlow<ScreenState<Message>>(ScreenState.Empty)
    val sendState: StateFlow<ScreenState<Message>> = _sendState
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
        refresh()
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
}
