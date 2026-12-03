
package com.example.impulse.ui.profile

import com.example.impulse.R
import com.example.impulse.data.model.Event
import com.example.impulse.data.model.News
import com.example.impulse.data.model.User
import com.example.impulse.data.repository.EventRepository.getAllEvents

object MockUser {

    private val friend1 = User(
        id = 2,
        firstName = "Александр",
        lastName = "Иванов",
        phoneNumber = "+375291111111",
        avatar = R.drawable.ic_avatar_placeholder,
        description = "",
        followers = emptyList(),
        following = emptyList(),
        events = emptyList(),
        news = emptyList()
    )

    private val friend2 = User(
        id = 3,
        firstName = "Мария",
        lastName = "Петрова",
        phoneNumber = "+375292222222",
        avatar = R.drawable.ic_avatar_placeholder,
        description = "",
        followers = emptyList(),
        following = emptyList(),
        events = emptyList(),
        news = emptyList()
    )

//    private val followers = List(153) { index ->
//        friend1.copy(id = 100L + index)
//    }
//
//    private val following = List(1533) { index ->
//        friend2.copy(id = 1000L + index)
//    }

    val currentUser = User(
        id = 1,
        firstName = "Антон",
        lastName = "Горкин",
        phoneNumber = "+375293333333",
        avatar = R.drawable.avatar_anton,
        description = "Какое-то описание профиля пользователя",

        followers = listOf(
            friend1,
            friend2
        ),

        following = listOf(
            friend1
        ),

        events = getAllEvents(),

//        events = listOf(
//            Event(
//                title = "Рождественский благотворительный концерт",
//                description = "Встреча, где через живопись, письмо или музыку мы прославляем Творца и открываем свои таланты.",
//                date = "10 Ноября",
//                time = "10:10",
//                authorName = "Антон Горкин",
//                authorAvatar = R.drawable.avatar_anton,
//                image = R.drawable.event_placeholder,
//                address = "ул. Кого-нибудь 45",
//                participants = 256
//            ),
//            Event(
//                title = "Помощь животным в приюте",
//                description = "Волонтёрская встреча. Поможем животным и пообщаемся с сотрудниками приюта.",
//                date = "15 Ноября",
//                time = "12:00",
//                authorName = "Антон Горкин",
//                authorAvatar = R.drawable.avatar_anton,
//                image = R.drawable.event_placeholder,
//                address = "ул. Лесная 5",
//                participants = 84
//            )
//        ),

        news = listOf(
            News(
                title = "Вечер без гаджетов — только мы, ковёр и пазл с сюжетом про большой ковчег.",
                description = "Вечер без гаджетов — только мы, ковёр и пазл с сюжетом про большой ковчег. Главным оказался не результат, а диалог. Малыш, рассматривая фигурки, вдруг спросил: «А правда, что в этой истории каждая тварь была важна?». Моменты, когда дети через старые истории учатся мыслить о важном — бесценны.\n\nИз таких искренних бесед и складывается атмосфера в семье, где каждому есть место.",
                author = "Антон Горкин",
                likes = 432,
                imageRes = R.drawable.news_placeholder,
                authorId = 2L,
                id = 1L
            ),
            News(
                title = "Небольшая история о добрых поступках",
                description = "Иногда даже небольшая помощь может сделать чей-то день намного лучше. Важно не забывать о людях вокруг нас.",
                author = "Антон Горкин",
                likes = 128,
                imageRes = R.drawable.news_placeholder,
                authorId = 2L,
                id = 1L
            )
        )
    )
}
