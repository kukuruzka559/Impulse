package com.example.impulse.ui.home

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.UpcomingEvent
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AppViewModel(application) {
    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L
    private val _showPastEvents = MutableStateFlow(false)
    val showPastEvents: StateFlow<Boolean> = _showPastEvents.asStateFlow()

    fun setShowPastEvents(show: Boolean) { _showPastEvents.value = show }

    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events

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

    suspend fun addToCalendar(id: Long) = container.calendarRepository.add(id)

    fun upcoming(events: List<Event>): List<UpcomingEvent> = events
        .asSequence()
        .filter { it.startAtMillis >= System.currentTimeMillis() }
        .sortedBy { it.startAtMillis }
        .take(5)
        .map { event ->
            UpcomingEvent(
                date = SimpleDateFormat("EE, d MMMM", Locale("ru")).format(Date(event.startAtMillis)).replaceFirstChar { it.uppercase() },
                title = event.title,
                time = "${time(event.startAtMillis)} - ${time(event.endAtMillis)}"
            )
        }.toList()

    private fun time(value: Long) = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(value))
}

