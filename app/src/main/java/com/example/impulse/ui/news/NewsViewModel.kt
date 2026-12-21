package com.example.impulse.ui.news

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Comment
import com.example.impulse.domain.model.News
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

class NewsViewModel(application: Application) : AppViewModel(application) {
    private val _news = MutableStateFlow<ScreenState<List<News>>>(ScreenState.Loading)
    val news: StateFlow<ScreenState<List<News>>> = _news
    private val _following = MutableStateFlow<ScreenState<Set<Long>>>(ScreenState.Loading)
    val following: StateFlow<ScreenState<Set<Long>>> = _following
    private var followingJob: Job? = null

    fun refreshFollowing() {
        followingJob?.cancel()
        followingJob = viewModelScope.launch {
            _following.value = ScreenState.Loading
            try {
                _following.value = ScreenState.Success(container.userRepository.followingIds())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _following.value = ScreenState.Error(error.userMessage())
            }
        }
    }

    private val _commentError = MutableStateFlow<String?>(null)
    val commentError: StateFlow<String?> = _commentError

    init {
        viewModelScope.launch {
            container.newsRepository.observeNews().collect { items ->
                _news.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { container.newsRepository.refreshNews() }
                .onFailure { _news.value = ScreenState.Error(it.userMessage(), _news.value.dataOrNull()) }
        }
    }

    fun refreshDetail(newsId: Long) {
        viewModelScope.launch {
            runCatching { container.newsRepository.refreshNews() }
                .onFailure { _news.value = ScreenState.Error(it.userMessage(), _news.value.dataOrNull()) }
            runCatching { container.newsRepository.refreshComments(newsId) }
                .onSuccess { _commentError.value = null }
                .onFailure { _commentError.value = it.userMessage() }
        }
    }

    fun toggleLike(newsId: Long) {
        val userId = container.authRepository.currentUser.value?.id ?: run {
            _commentError.value = "Войдите в приложение, чтобы поставить отметку «Нравится»."
            return
        }
        viewModelScope.launch {
            runCatching { container.newsRepository.toggleLike(newsId, userId) }
                .onFailure { _commentError.value = it.userMessage() }
        }
    }

    fun observeComments(newsId: Long): Flow<List<Comment>> = container.newsRepository.observeComments(newsId)

    fun refreshComments(newsId: Long) {
        viewModelScope.launch {
            runCatching { container.newsRepository.refreshComments(newsId) }
                .onSuccess { _commentError.value = null }
                .onFailure { _commentError.value = it.userMessage() }
        }
    }

    fun addComment(newsId: Long, content: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching { container.newsRepository.addComment(newsId, content) }
                .onSuccess { _commentError.value = null; onComplete(true) }
                .onFailure { _commentError.value = it.userMessage(); onComplete(false) }
        }
    }
}
