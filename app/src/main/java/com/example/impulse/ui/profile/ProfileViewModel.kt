package com.example.impulse.ui.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.User
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ProfileViewModel(application: Application) : AppViewModel(application) {
    private val _user = MutableStateFlow<ScreenState<User>>(ScreenState.Loading)
    val user: StateFlow<ScreenState<User>> = _user
    private val _news = MutableStateFlow<ScreenState<List<News>>>(ScreenState.Loading)
    val news: StateFlow<ScreenState<List<News>>> = _news
    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events
    private val _isOwnProfile = MutableStateFlow(true)
    val isOwnProfile: StateFlow<Boolean> = _isOwnProfile
    private val _isFollowing = MutableStateFlow(false)
    val isFollowing: StateFlow<Boolean> = _isFollowing
    private val _followLoading = MutableStateFlow(false)
    val followLoading: StateFlow<Boolean> = _followLoading
    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError

    private var profileId: Long? = null
    private var userJob: Job? = null
    private var newsJob: Job? = null
    private var eventsJob: Job? = null
    private var profileLoadJob: Job? = null

    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L

    suspend fun toggleLike(newsId: Long) {
        val userId = currentUserId
        check(userId > 0L) { "Войдите в приложение, чтобы поставить отметку «Нравится»." }
        container.newsRepository.toggleLike(newsId, userId)
    }

    suspend fun addEventToCalendar(eventId: Long) {
        container.eventRepository.join(eventId)
    }

    suspend fun createPrivateChat(userId: Long): Chat {
        check(userId > 0L && userId != currentUserId)
        return container.chatRepository.createPrivateChat(userId)
    }

    fun loadProfile(requestedId: Long? = null) {
        profileLoadJob?.cancel()
        profileLoadJob = viewModelScope.launch {
            val currentId = container.settings.currentUserId.first()
            if (currentId == null) {
                _user.value = ScreenState.Error("Нет авторизованного пользователя")
                return@launch
            }
            val id = requestedId ?: currentId
            profileId = id
            val own = id == currentId
            _isOwnProfile.value = own
            _followLoading.value = !own
            _actionError.value = null
            _isFollowing.value = false
            _user.value = ScreenState.Loading
            _news.value = ScreenState.Loading
            _events.value = ScreenState.Loading

            userJob?.cancel()
            newsJob?.cancel()
            eventsJob?.cancel()
            userJob = launch {
                container.userRepository.observeUser(id).collect { value ->
                    if (value != null) _user.value = ScreenState.Success(value)
                }
            }
            newsJob = launch {
                container.newsRepository.observeNews(id).collect { items ->
                    _news.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
                }
            }
            eventsJob = launch {
                container.eventRepository.observeByAuthor(id).collect { items ->
                    _events.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
                }
            }

            if (own) {
                runCatching { container.userRepository.refreshMe() }
                    .onFailure { _user.value = ScreenState.Error(it.userMessage(), _user.value.dataOrNull()) }
            } else {
                _user.value = ScreenState.Loading
                runCatching { container.userRepository.getProfile(id) }
                    .onSuccess { _user.value = ScreenState.Success(it) }
                    .onFailure { _user.value = ScreenState.Error(it.userMessage(), _user.value.dataOrNull()) }
                runCatching { container.userRepository.isFollowing(id) }
                    .onSuccess { _isFollowing.value = it }
                    .onFailure { _actionError.value = it.userMessage() }
                _followLoading.value = false
            }
            runCatching { container.newsRepository.refreshAuthored(id) }
                .onFailure { _news.value = ScreenState.Error(it.userMessage(), _news.value.dataOrNull()) }
            runCatching { container.eventRepository.refreshAuthored(id) }
                .onFailure { _events.value = ScreenState.Error(it.userMessage(), _events.value.dataOrNull()) }
        }
    }

    fun toggleFollow() {
        val id = profileId ?: return
        if (_isOwnProfile.value || _followLoading.value) return
        val wasFollowing = _isFollowing.value
        _followLoading.value = true
        _actionError.value = null
        viewModelScope.launch {
            runCatching {
                if (wasFollowing) container.userRepository.unfollow(id)
                else container.userRepository.follow(id)
            }.onSuccess {
                _isFollowing.value = !wasFollowing
            }.onFailure {
                _actionError.value = it.userMessage()
            }
            _followLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch { runCatching { container.authRepository.logout() } }
    }
}
