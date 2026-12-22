package com.example.impulse.ui.chat

import android.util.Base64
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.Event

data class SharedNewsPreview(
    val newsId: Long,
    val title: String,
    val description: String,
    val imageUrl: String?
)

object SharedNewsMessage {
    private const val PREFIX = "[[IMPULSE_NEWS_V1]]"

    fun encode(news: News): String = listOf(
        news.id.toString(),
        news.title,
        news.description.take(4000),
        news.imageUrl.orEmpty()
    ).joinToString("|") { value ->
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
    }.let { PREFIX + it }

    fun encode(event: Event): String = listOf(
        event.id.toString(),
        event.title,
        event.description.take(4000),
        event.imageUrl.orEmpty()
    ).joinToString("|") { value ->
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
    }.let { PREFIX + it }

    fun decode(content: String): SharedNewsPreview? {
        if (!content.startsWith(PREFIX)) return null
        return runCatching {
            val values = content.removePrefix(PREFIX).split('|').map { encoded ->
                String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            }
            require(values.size == 4)
            SharedNewsPreview(
                newsId = values[0].toLong(),
                title = values[1],
                description = values[2],
                imageUrl = values[3].ifBlank { null }
            )
        }.getOrNull()
    }
}
