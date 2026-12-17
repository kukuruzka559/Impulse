
package com.example.impulse.ui.calendar

import com.example.impulse.domain.model.Event

sealed class CalendarListItem {

    data class Year(
        val year: Int
    ) : CalendarListItem()

    data class Month(
        val year: Int,
        val month: Int
    ) : CalendarListItem()

    data class Day(
        val dateMillis: Long,
        val events: List<Event>
    ) : CalendarListItem()
}
