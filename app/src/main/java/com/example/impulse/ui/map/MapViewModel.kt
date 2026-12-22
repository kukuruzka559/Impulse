package com.example.impulse.ui.map

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MapViewModel(application: Application) : AppViewModel(application) {
    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events
    val currentUser = container.authRepository.currentUser

    suspend fun joinEvent(id: Long) = container.eventRepository.join(id)

    init {
        viewModelScope.launch {
            container.eventRepository.observeEvents().collect { items ->
                _events.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { container.eventRepository.refreshEvents() }
                .onFailure { _events.value = ScreenState.Error(it.userMessage(), _events.value.dataOrNull()) }
        }
    }
}
