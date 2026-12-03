package com.example.impulse.data.repository


import com.example.impulse.data.model.Chat

object ChatRepository {

    val groups = mutableListOf(
        Chat(
            "Название",
            "Ежедневная порция Слова: как небольшой стих из Притч может...",
            "ПН"
        ),
        Chat(
            "Волонтёры Минска",
            "Обсуждение предстоящих мероприятий",
            "ВТ"
        )
    )

    val personalChats = mutableListOf(
        Chat(
            "Антон Горкин",
            "Привет! Увидимся на мероприятии?",
            "СР"
        ),
        Chat(
            "Мария Иванова",
            "Спасибо за помощь!",
            "ЧТ"
        )
    )

    fun addGroup(title: String, description: String) {
        groups.add(
            0,
            Chat(
                title,
                description.ifBlank { "Группа создана" },
                "СЕГОДНЯ"
            )
        )
    }
}