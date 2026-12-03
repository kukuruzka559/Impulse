
package com.example.impulse.data.repository

import com.example.impulse.data.model.Event
import java.util.Calendar

object EventRepository {

    private val events = mutableListOf<Event>()

    private var nextId = 1L

    init {
        val today = Calendar.getInstance()

        fun time(hour: Int, minute: Int = 0): Long {
            return (today.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        events.addAll(
            listOf(
                Event(
                    id = nextId++,
                    title = "Уборка листьев",
                    description = "Помогаем благоустроить территорию нашего района.",
                    authorId = 1L,
                    authorName = "Антон Горкин",
                    startAtMillis = time(9),
                    endAtMillis = time(11),
                    location = "ул. Кого-нибудь 54",
                    participantsCount = 112,
                    visibility = "Для всех"
                ),

                Event(
                    id = nextId++,
                    title = "Встреча волонтёров",
                    description = "Обсуждаем предстоящие мероприятия и планы.",
                    authorId = 1L,
                    authorName = "Антон Горкин",
                    startAtMillis = time(14),
                    endAtMillis = time(15),
                    location = "Минск, центр города",
                    participantsCount = 24,
                    visibility = "Для подписчиков и друзей"
                ),

                Event(
                    id = nextId++,
                    title = "Прогулка в парке",
                    description = "Совместная прогулка и знакомство.",
                    authorId = 2L,
                    authorName = "Мария Иванова",
                    startAtMillis = time(12),
                    endAtMillis = time(14),
                    location = "Парк Победы",
                    participantsCount = 18,
                    visibility = "Для всех"
                ),

                Event(
                    id = nextId++,
                    title = "Рождественский концерт",
                    description = "Благотворительное музыкальное мероприятие.",
                    authorId = 1L,
                    authorName = "Антон Горкин",
                    startAtMillis = time(17),
                    endAtMillis = time(20),
                    location = "Минск, концертный зал",
                    participantsCount = 256,
                    visibility = "Для друзей"
                )
            )
        )
    }

    // Все мероприятия
    fun getAllEvents(): List<Event> {
        return events.sortedBy { it.startAtMillis }
    }

    // Мероприятия конкретного пользователя
    fun getEventsByAuthor(authorId: Long): List<Event> {
        return events
            .filter { it.authorId == authorId }
            .sortedBy { it.startAtMillis }
    }

    // Мероприятия конкретного пользователя на выбранный день
    fun getEventsByAuthorAndDate(
        authorId: Long,
        dateStartMillis: Long,
        dateEndMillis: Long
    ): List<Event> {
        return events
            .filter {
                it.authorId == authorId &&
                        it.startAtMillis < dateEndMillis &&
                        it.endAtMillis > dateStartMillis
            }
            .sortedBy { it.startAtMillis }
    }

    // Добавление нового мероприятия
    fun addEvent(event: Event) {
        events.add(event)
    }

    // Генерация ID для нового мероприятия
    fun generateId(): Long {
        return nextId++
    }
}
