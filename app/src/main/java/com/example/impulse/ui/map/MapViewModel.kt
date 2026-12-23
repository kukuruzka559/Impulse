package com.example.impulse.ui.map

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MapViewModel(application: Application) : AppViewModel(application) {
    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events
    private val _calendarEventIds = MutableStateFlow<Set<Long>>(emptySet())
    val calendarEventIds: StateFlow<Set<Long>> = _calendarEventIds.asStateFlow()
    private val _joiningEventIds = MutableStateFlow<Set<Long>>(emptySet())
    val joiningEventIds: StateFlow<Set<Long>> = _joiningEventIds.asStateFlow()
    val currentUser = container.authRepository.currentUser

    suspend fun joinEvent(id: Long) = container.eventRepository.join(id)

    fun markJoining(id: Long) {
        _joiningEventIds.value = _joiningEventIds.value + id
    }

    fun clearJoining(id: Long) {
        _joiningEventIds.value = _joiningEventIds.value - id
    }

    fun markInCalendar(id: Long) {
        _calendarEventIds.value = _calendarEventIds.value + id
    }

    init {
        viewModelScope.launch {
            container.eventRepository.observeEvents().collect { items ->
                _events.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val userId = currentUser.value?.id ?: -1L
            if (userId > 0) {
                runCatching { container.eventRepository.refreshJoined(userId) }
                    .onSuccess { _calendarEventIds.value = it }
            }
            runCatching { container.eventRepository.refreshEvents() }
                .onFailure { _events.value = ScreenState.Error(it.userMessage(), _events.value.dataOrNull()) }
        }
    }
}
