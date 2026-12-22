package com.example.impulse.data.repository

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
            .mapNotNull { it.toEvent() }
            .sortedBy { it.startAtMillis }
    }

    suspend fun add(eventId: Long) {
        val entry = apiRequest(gson) { remote.calendar.add(eventId) }.toEvent() ?: return
        _entries.value = (_entries.value.filterNot { it.id == eventId } + entry)
            .sortedBy { it.startAtMillis }
    }
}
