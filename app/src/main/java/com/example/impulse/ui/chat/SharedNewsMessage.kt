package com.example.impulse.ui.chat

import android.util.Base64
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.Event

data class SharedNewsPreview(
    val id: Long,
    val title: String,
    val description: String,
    val imageUrl: String?,
    val isEvent: Boolean
)

object SharedNewsMessage {
    private const val NEWS_PREFIX = "[[IMPULSE_NEWS_V1]]"
    private const val EVENT_PREFIX = "[[IMPULSE_EVENT_V1]]"

    fun encode(news: News): String = encodePayload(
        NEWS_PREFIX,
        news.id,
        news.title,
        news.description,
        news.imageUrl
    )

    fun encode(event: Event): String = encodePayload(
        EVENT_PREFIX,
        event.id,
        event.title,
        event.description,
        event.imageUrl
    )

    private fun encodePayload(
        prefix: String,
        id: Long,
        title: String,
        description: String,
        imageUrl: String?
    ): String = listOf(
        id.toString(),
        title,
        description.take(4000),
        imageUrl.orEmpty()
    ).joinToString("|") { value ->
        Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
    }.let { prefix + it }

    fun decode(content: String): SharedNewsPreview? {
        val isEvent = when {
            content.startsWith(EVENT_PREFIX) -> true
            content.startsWith(NEWS_PREFIX) -> false
            else -> return null
        }
        val prefix = if (isEvent) EVENT_PREFIX else NEWS_PREFIX
        return runCatching {
            val values = content.removePrefix(prefix).split('|').map { encoded ->
                String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            }
            require(values.size == 4)
            SharedNewsPreview(
                id = values[0].toLong(),
                title = values[1],
                description = values[2],
                imageUrl = values[3].ifBlank { null },
                isEvent = isEvent
            )
        }.getOrNull()
    }
}
