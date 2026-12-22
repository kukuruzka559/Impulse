package com.example.impulse.ui.calendar

import com.example.impulse.domain.model.Event
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun startOfMonth(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = startOfDay(millis)
    set(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis

internal fun addDays(millis: Long, days: Int): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    add(Calendar.DAY_OF_MONTH, days)
}.timeInMillis

internal fun addMonths(millis: Long, months: Int): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    add(Calendar.MONTH, months)
}.timeInMillis

internal fun isSameMonth(firstMillis: Long, secondMillis: Long): Boolean {
    val first = Calendar.getInstance().apply { timeInMillis = firstMillis }
    val second = Calendar.getInstance().apply { timeInMillis = secondMillis }
    return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
        first.get(Calendar.MONTH) == second.get(Calendar.MONTH)
}

internal fun formatMonthYear(millis: Long): String =
    SimpleDateFormat("LLLL, yyyy", Locale("ru"))
        .format(Date(millis))
        .replaceFirstChar { it.uppercase() }

internal fun formatMonthDayYear(millis: Long): String =
    SimpleDateFormat("LLLL d, yyyy", Locale("ru"))
        .format(Date(millis))
        .replaceFirstChar { it.uppercase() }

internal fun eventsOnDay(events: List<Event>, dayStart: Long): List<Event> {
    val dayEnd = addDays(dayStart, 1)
    return events
        .filter { event ->
            val eventEnd = maxOf(event.endAtMillis, event.startAtMillis + 1)
            event.startAtMillis < dayEnd && eventEnd > dayStart
        }
        .sortedBy { it.startAtMillis }
}
