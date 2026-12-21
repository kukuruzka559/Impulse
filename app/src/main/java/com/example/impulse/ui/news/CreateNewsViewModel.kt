package com.example.impulse.ui.news

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.data.remote.dto.NewsRequestDto
import com.example.impulse.domain.model.NewsCreationResult
import com.example.impulse.domain.model.News
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class CreateNewsViewModel(application: Application) : AppViewModel(application) {
    private val _createdNews = MutableStateFlow<ScreenState<NewsCreationResult>>(ScreenState.Empty)
    val createdNews: StateFlow<ScreenState<NewsCreationResult>> = _createdNews
    private val _updatedNews = MutableStateFlow<ScreenState<News>>(ScreenState.Empty)
    val updatedNews: StateFlow<ScreenState<News>> = _updatedNews
    private val _deletedNews = MutableStateFlow<ScreenState<Unit>>(ScreenState.Empty)
    val deletedNews: StateFlow<ScreenState<Unit>> = _deletedNews

    fun create(request: NewsRequestDto, coverFile: MultipartBody.Part?) {
        _createdNews.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.newsRepository.create(request, coverFile) }
                .onSuccess { _createdNews.value = ScreenState.Success(it) }
                .onFailure { _createdNews.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun update(id: Long, request: NewsRequestDto, coverFile: MultipartBody.Part?) {
        _updatedNews.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.newsRepository.update(id, request, coverFile) }
                .onSuccess { _updatedNews.value = ScreenState.Success(it) }
                .onFailure { _updatedNews.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun delete(id: Long) {
        _deletedNews.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.newsRepository.delete(id) }
                .onSuccess { _deletedNews.value = ScreenState.Success(Unit) }
                .onFailure { _deletedNews.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
