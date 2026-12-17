package com.example.impulse.ui.create_event

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.EventCreationResult
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

class CreateEventViewModel(application: Application) : AppViewModel(application) {
    private val _createdEvent = MutableStateFlow<ScreenState<EventCreationResult>>(ScreenState.Empty)
    val createdEvent: StateFlow<ScreenState<EventCreationResult>> = _createdEvent

    fun create(request: EventRequestDto, coverFile: MultipartBody.Part?) {
        _createdEvent.value = ScreenState.Loading
        viewModelScope.launch {
            runCatching { container.eventRepository.create(request, coverFile) }
                .onSuccess { _createdEvent.value = ScreenState.Success(it) }
                .onFailure { _createdEvent.value = ScreenState.Error(it.userMessage()) }
        }
    }
}
