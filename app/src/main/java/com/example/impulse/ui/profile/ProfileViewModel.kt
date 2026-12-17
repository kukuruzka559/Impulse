package com.example.impulse.ui.profile

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.User
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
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

    init {
        viewModelScope.launch {
            container.userRepository.observeMe().collect { user ->
                _user.value = if (user == null) ScreenState.Empty else ScreenState.Success(user)
            }
        }
        viewModelScope.launch {
            val id = container.settings.currentUserId.first() ?: return@launch
            container.newsRepository.observeNews(id).collect { items ->
                _news.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
        viewModelScope.launch {
            val id = container.settings.currentUserId.first() ?: return@launch
            container.eventRepository.observeByAuthor(id).collect { items ->
                _events.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching {
                val user = container.userRepository.refreshMe()
                container.newsRepository.refreshAuthored(user.id)
                container.eventRepository.refreshAuthored(user.id)
            }.onFailure { error ->
                _user.value = ScreenState.Error(error.userMessage(), _user.value.dataOrNull())
                _news.value = ScreenState.Error(error.userMessage(), _news.value.dataOrNull())
                _events.value = ScreenState.Error(error.userMessage(), _events.value.dataOrNull())
            }
        }
    }

    fun logout() {
        viewModelScope.launch { runCatching { container.authRepository.logout() } }
    }
}
