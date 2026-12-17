
package com.example.impulse.data.source.fake

import com.example.impulse.R
import com.example.impulse.data.model.News

object MockNews {

    val allNews = listOf(
        News(
            id = 1,
            title = "Вечер без гаджетов — только мы, ковёр и пазл с сюжетом про большой ковчег.",
            description = """
                Вечер без гаджетов — только мы, ковёр и пазл с сюжетом про большой ковчег.
                Главным оказался не результат, а диалог. Малыш, рассматривая фигурки,
                вдруг спросил: «А правда, что в этой истории каждая тварь была важна?».
                Моменты, когда дети через старые истории учатся мыслить о важном — бесценны.

                Из таких искренних бесед и складывается атмосфера в семье,
                где каждому есть место.
            """.trimIndent(),
            author = "Антон Горкин",
            authorId = 1,
            likes = 432,
            imageRes = R.drawable.news_placeholder
        ),

        News(
            id = 2,
            title = "Рождественский благотворительный концерт",
            description = "Встреча, где через живопись, письмо или музыку мы прославляем Творца и открываем свои таланты.",
            author = "Антон Горкин",
            authorId = 1,
            likes = 256,
            imageRes = R.drawable.news_placeholder


        ),

        News(
            id = 3,
            title = "Помощь животным в приюте",
            description = "Приглашаем всех желающих провести время с животными, помочь приюту и подарить внимание его обитателям.",
            author = "Мария Иванова",
            authorId = 2,
            likes = 128,
            imageRes = R.drawable.news_placeholder


        ),

        News(
            id = 4,
            title = "Городской субботник",
            description = "Давайте вместе сделаем наш город чище. Присоединяйтесь к волонтёрам и помогайте благоустраивать городские пространства.",
            author = "Александр Петров",
            authorId = 3,
            likes = 87,
            imageRes = R.drawable.news_placeholder


        ),

        News(
            id = 5,
            title = "Творческая встреча для всех желающих",
            description = "Общение, творчество и новые знакомства. Приходите провести время в приятной компании.",
            author = "Антон Горкин",
            authorId = 1,
            likes = 194,
            imageRes = R.drawable.news_placeholder


        )
    )

    fun getNewsByAuthor(authorId: Long): List<News> {
        return allNews.filter { it.authorId == authorId }
    }
}
