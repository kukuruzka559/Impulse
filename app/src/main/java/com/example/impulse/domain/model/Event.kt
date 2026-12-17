
package com.example.impulse.domain.model



data class Event(
    val id: Long,
    val title: String,
    val description: String,

    // Автор
    val authorId: Long,
    val authorName: String,

    // Дата и время в миллисекундах Unix
    val startAtMillis: Long,
    val endAtMillis: Long,

    // Место проведения
    val location: String,

    // Количество участников
    val participantsCount: Int,

    // Видимость мероприятия
    val visibility: String,

    val imageUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val authorAvatarUrl: String? = null
)


data class UpcomingEvent(
    val date: String,
    val title: String,
    val time: String
)

