
package com.example.impulse.data.model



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

    // Изображение, выбранное пользователем
    val imageUri: String? = null,

    // Изображение из ресурсов приложения для тестовых данных
    val imageRes: Int? = null
)


data class UpcomingEvent(
    val date: String,
    val title: String,
    val time: String
)

