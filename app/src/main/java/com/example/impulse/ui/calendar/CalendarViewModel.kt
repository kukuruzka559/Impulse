package com.example.impulse.ui.calendar

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class CalendarViewModel(application: Application) : AppViewModel(application) {
    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events

    private val error = MutableStateFlow<Throwable?>(null)

    init {
        val calendarEvents = combine(
            container.calendarRepository.entries,
            container.eventRepository.observeEvents(),
            container.authRepository.currentUser
        ) { entries, events, user ->
            val eventsById = events.associateBy { it.id }
            val fromCalendar = entries.map { entry -> eventsById[entry.id] ?: entry }
            val authored = user?.let { current ->
                events.filter { it.authorId == current.id }
            }.orEmpty()
            (fromCalendar + authored).distinctBy { it.id }.sortedBy { it.startAtMillis }
        }

        viewModelScope.launch {
            combine(calendarEvents, error) { items, failure ->
                when {
                    failure != null -> ScreenState.Error(failure.userMessage(), items.ifEmpty { null })
                    items.isEmpty() -> ScreenState.Empty
                    else -> ScreenState.Success(items)
                }
            }.collect { _events.value = it }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val uid = container.authRepository.currentUser.value?.id
            val eventsError = runCatching { container.eventRepository.refreshEvents() }.exceptionOrNull()
            if (uid != null) {
                runCatching { container.eventRepository.refreshAuthored(uid) }
            }
            val calendarError = runCatching { container.calendarRepository.refresh() }.exceptionOrNull()
            error.value = calendarError ?: eventsError
        }
    }
}
