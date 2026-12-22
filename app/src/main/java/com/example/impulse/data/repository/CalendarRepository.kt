package com.example.impulse.data.repository

import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.remote.dto.CalendarEntryDto
import com.example.impulse.data.mapper.toEvent
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Event
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CalendarRepository(
    private val remote: ImpulseRemoteDataSource,
    private val gson: Gson
) {
    private val _entries = MutableStateFlow<List<Event>>(emptyList())
    val entries: StateFlow<List<Event>> = _entries.asStateFlow()

    suspend fun refresh() {
        _entries.value = apiRequest(gson) { remote.calendar.list() }
            .mapNotNull { entry -> resolveEvent(entry) }
            .sortedBy { it.startAtMillis }
    }

    suspend fun add(eventId: Long) {
        val entry = apiRequest(gson) { remote.calendar.add(eventId) }
        val event = resolveEvent(entry) ?: return
        _entries.value = (_entries.value.filterNot { it.id == eventId } + event)
            .sortedBy { it.startAtMillis }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    private suspend fun resolveEvent(entry: CalendarEntryDto): Event? {
        val id = entry.eventId ?: return null
        val details = runCatching { apiRequest(gson) { remote.events.get(id) }.toDomain() }.getOrNull()
        return details ?: entry.toEvent()
    }
}
