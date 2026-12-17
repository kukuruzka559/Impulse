package com.example.impulse.ui.auth

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.data.remote.dto.ProfileRequestDto
import com.example.impulse.data.remote.dto.RegisterRequestDto
import com.example.impulse.domain.model.User
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class AuthViewModel(application: Application) : AppViewModel(application) {
    private val _state = MutableStateFlow<ScreenState<User>>(ScreenState.Empty)
    val state: StateFlow<ScreenState<User>> = _state
    val session = container.authRepository.currentUser
    private val _avatarState = MutableStateFlow<ScreenState<User>>(ScreenState.Empty)
    val avatarState: StateFlow<ScreenState<User>> = _avatarState
    fun currentUser(): User? = container.authRepository.currentUser.value

    fun login(phone: String, password: String) {
        _state.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.authRepository.login(phone, password) }
                .onSuccess { _state.value = ScreenState.Success(it) }
                .onFailure { _state.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun register(request: RegisterRequestDto) {
        _state.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.authRepository.register(request) }
                .onSuccess { _state.value = ScreenState.Success(it) }
                .onFailure { _state.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun uploadAvatar(file: MultipartBody.Part) {
        _avatarState.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.authRepository.uploadAvatar(file) }
                .onSuccess { _avatarState.value = ScreenState.Success(it) }
                .onFailure { _avatarState.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun restoreSession() {
        _state.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.authRepository.restoreSession() }
                .onSuccess { user -> _state.value = if (user == null) ScreenState.Empty else ScreenState.Success(user) }
                .onFailure { _state.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun updateProfile(request: ProfileRequestDto) {
        _state.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.userRepository.updateMe(request) }
                .onSuccess { _state.value = ScreenState.Success(it) }
                .onFailure { _state.value = ScreenState.Error(it.userMessage()) }
        }
    }

    fun logout() {
        _state.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.authRepository.logout() }
                .onSuccess { _state.value = ScreenState.Empty }
                .onFailure { _state.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
