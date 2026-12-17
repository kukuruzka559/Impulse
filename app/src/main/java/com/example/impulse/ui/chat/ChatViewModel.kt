package com.example.impulse.ui.chat

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.Contact
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AppViewModel(application) {
    private val _chats = MutableStateFlow<ScreenState<List<Chat>>>(ScreenState.Loading)
    val chats: StateFlow<ScreenState<List<Chat>>> = _chats
    private val _contacts = MutableStateFlow<ScreenState<List<Contact>>>(ScreenState.Loading)
    val contacts: StateFlow<ScreenState<List<Contact>>> = _contacts
    private val _createdChat = MutableStateFlow<ScreenState<Chat>>(ScreenState.Empty)
    val createdChat: StateFlow<ScreenState<Chat>> = _createdChat
    private var contactsJob: Job? = null

    init {
        viewModelScope.launch {
            container.chatRepository.observeChats().collect { items ->
                _chats.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refreshChats() {
        viewModelScope.launch {
            runCatching { container.chatRepository.refreshChats() }
                .onFailure { _chats.value = ScreenState.Error(it.userMessage(), _chats.value.dataOrNull()) }
        }
    }

    fun searchContacts(query: String = "") {
        contactsJob?.cancel()
        contactsJob = viewModelScope.launch {
            launch {
                container.userRepository.observeSearch(query).collect { items ->
                    if (items.isNotEmpty()) _contacts.value = ScreenState.Success(items)
                }
            }
            runCatching { container.userRepository.refreshSearch(query) }
                .onSuccess { _contacts.value = if (it.isEmpty()) ScreenState.Empty else ScreenState.Success(it) }
                .onFailure { _contacts.value = ScreenState.Error(it.userMessage(), _contacts.value.dataOrNull()) }
        }
    }

    fun createPrivateChat(userId: Long) {
        _createdChat.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.chatRepository.createPrivateChat(userId) }
                .onSuccess { _createdChat.value = ScreenState.Success(it) }
                .onFailure { _createdChat.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun createGroup(title: String, description: String, memberIds: List<Long>) {
        _createdChat.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.chatRepository.createGroup(title, description, memberIds) }
                .onSuccess { _createdChat.value = ScreenState.Success(it) }
                .onFailure { _createdChat.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
