package com.example.impulse.ui.calendar

import com.example.impulse.domain.model.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarSearchTest {

    private fun event(
        id: Long,
        title: String = "Мероприятие",
        description: String = "Описание",
        authorName: String = "Автор",
        location: String = "Москва"
    ) = Event(
        id = id,
        title = title,
        description = description,
        authorId = 1L,
        authorName = authorName,
        startAtMillis = 0L,
        endAtMillis = 1L,
        location = location,
        participantsCount = 0,
        visibility = "PUBLIC"
    )

    @Test
    fun blankQueryReturnsAllEvents() {
        val events = listOf(event(1L, title = "Субботник"), event(2L, title = "Лекция"))

        assertEquals(events, filterCalendarEvents(events, ""))
        assertEquals(events, filterCalendarEvents(events, "   "))
    }

    @Test
    fun queryMatchesTitleIgnoringCaseAndSpaces() {
        val events = listOf(event(1L, title = "Летний субботник"), event(2L, title = "Лекция по истории"))

        val result = filterCalendarEvents(events, "  СУББОТНИК ")

        assertEquals(listOf(events[0]), result)
    }

    @Test
    fun queryMatchesDescriptionAuthorAndLocation() {
        val byDescription = event(1L, description = "Уберём парк у реки")
        val byAuthor = event(2L, authorName = "Иван Петров")
        val byLocation = event(3L, location = "Казань, Кремль")
        val events = listOf(byDescription, byAuthor, byLocation)

        assertEquals(listOf(byDescription), filterCalendarEvents(events, "парк"))
        assertEquals(listOf(byAuthor), filterCalendarEvents(events, "петров"))
        assertEquals(listOf(byLocation), filterCalendarEvents(events, "казань"))
    }

    @Test
    fun nonMatchingQueryReturnsEmptyList() {
        val events = listOf(event(1L, title = "Субботник"), event(2L, title = "Лекция"))

        assertTrue(filterCalendarEvents(events, "концерт").isEmpty())
    }
}
