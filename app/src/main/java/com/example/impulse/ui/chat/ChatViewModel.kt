package com.example.impulse.ui.chat

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.Contact
import com.example.impulse.domain.model.GroupCreationResult
import com.example.impulse.domain.model.Message
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class ChatViewModel(application: Application) : AppViewModel(application) {
    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L
    private val _chats = MutableStateFlow<ScreenState<List<Chat>>>(ScreenState.Loading)
    val chats: StateFlow<ScreenState<List<Chat>>> = _chats
    private val _contacts = MutableStateFlow<ScreenState<List<Contact>>>(ScreenState.Loading)
    val contacts: StateFlow<ScreenState<List<Contact>>> = _contacts
    private val _followedContacts = MutableStateFlow<ScreenState<List<Contact>>>(ScreenState.Loading)
    val followedContacts: StateFlow<ScreenState<List<Contact>>> = _followedContacts
    private var allFollowedContacts: List<Contact> = emptyList()
    private var followedContactsQuery = ""
    private val _createdChat = MutableStateFlow<ScreenState<Chat>>(ScreenState.Empty)
    val createdChat: StateFlow<ScreenState<Chat>> = _createdChat
    private val _createdGroup = MutableStateFlow<ScreenState<GroupCreationResult>>(ScreenState.Empty)
    val createdGroup: StateFlow<ScreenState<GroupCreationResult>> = _createdGroup
    private var contactsJob: Job? = null
    private var newMessageContactsJob: Job? = null
    private var messageSearchJob: Job? = null
    private val _matchingMessages = MutableStateFlow<List<Message>>(emptyList())
    val matchingMessages: StateFlow<List<Message>> = _matchingMessages

    init {
        viewModelScope.launch {
            container.chatRepository.observeChats().collect { items ->
                _chats.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refreshChats() {
        viewModelScope.launch {
            try {
                container.chatRepository.ensureSelfChat()
                val chats = container.chatRepository.observeChats().first()
                coroutineScope {
                    chats.map { chat ->
                        async {
                            runCatching { container.messageRepository.refreshHistory(chat.id) }
                        }
                    }.awaitAll()
                }
            } catch (error: Exception) {
                _chats.value = ScreenState.Error(error.userMessage(), _chats.value.dataOrNull())
            }
        }
    }

    suspend fun chatsForSharing(): List<Chat> {
        runCatching { container.chatRepository.ensureSelfChat() }
        return container.chatRepository.observeChats().first()
    }

    suspend fun sendNewsToChat(chatId: Long, content: String) {
        container.messageRepository.send(chatId, content)
    }

    suspend fun sendNewsToUser(userId: Long, content: String) {
        val chat = container.chatRepository.createPrivateChat(userId)
        container.messageRepository.send(chat.id, content)
    }

    fun searchContacts(query: String = "") {
        contactsJob?.cancel()
        _contacts.value = ScreenState.Loading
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

    fun loadNewMessageContacts(query: String = "") {
        newMessageContactsJob?.cancel()
        _contacts.value = ScreenState.Loading
        newMessageContactsJob = viewModelScope.launch {
            val normalizedQuery = query.trim()
            runCatching {
                if (normalizedQuery.isNotEmpty()) {
                    container.userRepository.refreshSearch(normalizedQuery)
                        .filter { it.id != currentUserId }
                        .distinctBy(Contact::id)
                        .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
                } else {
                    coroutineScope {
                        val following = async { container.userRepository.getFollowing(currentUserId) }
                        val followers = async { container.userRepository.getFollowers(currentUserId).map { it.id }.toSet() }
                        val followingUsers = following.await()
                        val mutualIds = followingUsers.map { it.id }.toSet().intersect(followers.await()) - currentUserId
                        followingUsers
                            .asSequence()
                            .filter { it.id in mutualIds }
                            .map { user ->
                                Contact(
                                    id = user.id,
                                    name = user.fullName.ifBlank { "Пользователь ${user.id}" },
                                    status = "",
                                    initials = (user.firstName.firstOrNull()?.toString().orEmpty() + user.lastName.firstOrNull()?.toString().orEmpty()).ifBlank { "?" },
                                    avatarUrl = user.avatarUrl
                                )
                            }
                            .distinctBy(Contact::id)
                            .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
                            .toList()
                    }
                }
            }.onSuccess { items ->
                _contacts.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }.onFailure { error ->
                _contacts.value = ScreenState.Error(error.userMessage(), _contacts.value.dataOrNull())
            }
        }
    }

    fun loadFollowedContacts() {
        _followedContacts.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching {
                container.userRepository.getFollowing(currentUserId)
                    .map { user ->
                        Contact(
                            id = user.id,
                            name = user.fullName.ifBlank { "Пользователь ${user.id}" },
                            status = "",
                            initials = (user.firstName.firstOrNull()?.toString().orEmpty() + user.lastName.firstOrNull()?.toString().orEmpty()).ifBlank { "?" },
                            avatarUrl = user.avatarUrl
                        )
                    }
                    .distinctBy(Contact::id)
                    .sortedWith(compareBy<Contact>({ nameAlphabetGroup(it.name) }, { it.name.lowercase(java.util.Locale.ROOT) }))
            }.onSuccess { contacts ->
                allFollowedContacts = contacts
                publishFollowedContacts()
            }.onFailure { error ->
                _followedContacts.value = ScreenState.Error(error.userMessage())
            }
        }
    }

    fun filterFollowedContacts(query: String) {
        followedContactsQuery = query.trim()
        publishFollowedContacts()
    }

    private fun publishFollowedContacts() {
        val filtered = if (followedContactsQuery.isBlank()) allFollowedContacts else allFollowedContacts.filter {
            it.name.contains(followedContactsQuery, ignoreCase = true)
        }
        _followedContacts.value = if (filtered.isEmpty()) ScreenState.Empty else ScreenState.Success(filtered)
    }

    private fun nameAlphabetGroup(name: String): Int {
        val first = name.firstOrNull()?.uppercaseChar() ?: return 2
        return when {
            first in 'A'..'Z' -> 0
            first in 'А'..'Я' || first == 'Ё' -> 1
            else -> 2
        }
    }

    fun searchMessages(query: String) {
        messageSearchJob?.cancel()
        if (query.isBlank()) {
            _matchingMessages.value = emptyList()
            return
        }
        messageSearchJob = viewModelScope.launch {
            container.messageRepository.searchMessages(query.trim()).collect { _matchingMessages.value = it }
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

    fun createGroup(title: String, description: String, memberIds: List<Long>, groupImage: MultipartBody.Part?) {
        _createdGroup.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.chatRepository.createGroup(title, description, memberIds, groupImage) }
                .onSuccess { _createdGroup.value = ScreenState.Success(it) }
                .onFailure { _createdGroup.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
