package com.example.impulse.ui.calendar

import com.example.impulse.domain.model.Event

internal fun filterCalendarEvents(events: List<Event>, query: String): List<Event> {
    val trimmed = query.trim()
    if (trimmed.isBlank()) return events
    return events.filter { event ->
        event.title.contains(trimmed, ignoreCase = true) ||
            event.description.contains(trimmed, ignoreCase = true) ||
            event.authorName.contains(trimmed, ignoreCase = true) ||
            event.location.contains(trimmed, ignoreCase = true)
    }
}
