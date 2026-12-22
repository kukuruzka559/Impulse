package com.example.impulse.ui.calendar

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.impulse.domain.model.Event
import com.example.impulse.ui.AppViewModel
import com.example.impulse.ui.ScreenState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CalendarViewModel(application: Application) : AppViewModel(application) {
    private val _events = MutableStateFlow<ScreenState<List<Event>>>(ScreenState.Loading)
    val events: StateFlow<ScreenState<List<Event>>> = _events
    val currentUserId: Long get() = container.authRepository.currentUser.value?.id ?: -1L

    fun refresh() {
        viewModelScope.launch {
            val cached = _events.value.dataOrNull()
            runCatching { loadCalendarEvents() }
                .onFailure { _events.value = ScreenState.Error(it.userMessage(), cached) }
        }
    }

    suspend fun removeFromCalendar(event: Event): Boolean {
        val userId = currentUserId
        check(userId > 0L) { "Не удалось определить текущего пользователя" }

        val isAuthor = event.authorId == userId
        if (isAuthor) {
            container.eventRepository.delete(event.id)
        } else {
            container.eventRepository.leave(event.id)
        }

        val remaining = _events.value.dataOrNull().orEmpty().filterNot { it.id == event.id }
        _events.value = if (remaining.isEmpty()) ScreenState.Empty else ScreenState.Success(remaining)

        runCatching { loadCalendarEvents() }
            .onFailure { _events.value = if (remaining.isEmpty()) ScreenState.Empty else ScreenState.Success(remaining) }

        return isAuthor
    }

    private suspend fun loadCalendarEvents() {
        val userId = currentUserId
        if (userId <= 0L) {
            _events.value = ScreenState.Empty
            return
        }

        val items = container.eventRepository.refreshCalendarEvents(userId)
        _events.value = if (items.isEmpty()) ScreenState.Empty else ScreenState.Success(items)
    }
}
