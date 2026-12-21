package com.example.impulse.ui.settings

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.domain.model.User
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class SettingsViewModel(application: Application) : AppViewModel(application) {
    private val _user = MutableStateFlow<ScreenState<User>>(ScreenState.Loading)
    val user: StateFlow<ScreenState<User>> = _user

    fun load() {
        viewModelScope.launch {
            runCatching { container.userRepository.refreshMe() }
                .onSuccess { _user.value = ScreenState.Success(it) }
                .onFailure { _user.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun save(request: ProfileRequestDto, avatar: MultipartBody.Part?) {
        _user.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching {
                val avatarUrl = if (avatar != null) container.authRepository.uploadAvatar(avatar).avatarUrl else request.avatarUrl
                container.userRepository.updateMe(request.copy(avatarUrl = avatarUrl))
            }.onSuccess { _user.value = ScreenState.Success(it) }
                .onFailure { _user.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
