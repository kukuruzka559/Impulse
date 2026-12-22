package com.example.impulse.data.mapper

import com.example.impulse.data.local.dao.ChatWithParticipants
import com.example.impulse.data.local.entity.ChatEntity
import com.example.impulse.data.local.entity.ChatParticipantEntity
import com.example.impulse.data.local.entity.CommentEntity
import com.example.impulse.data.local.entity.EventEntity
import com.example.impulse.data.local.entity.MessageEntity
import com.example.impulse.data.local.entity.NewsEntity
import com.example.impulse.data.local.entity.UserEntity
import com.example.impulse.data.remote.dto.CalendarEntryDto
import com.example.impulse.data.remote.dto.ChatDto
import com.example.impulse.data.remote.dto.CommentDto
import com.example.impulse.data.remote.dto.EventDto
import com.example.impulse.data.remote.dto.MessageDto
import com.example.impulse.data.remote.dto.NewsDto
import com.example.impulse.data.remote.dto.UserDto
import com.example.impulse.domain.model.Chat
import com.example.impulse.domain.model.Comment
import com.example.impulse.domain.model.Contact
import com.example.impulse.domain.model.Event
import com.example.impulse.domain.model.Message
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.User
import java.time.Instant
import java.time.OffsetDateTime

fun UserDto.toEntity() = UserEntity(
    id = requireNotNull(id) { "User response has no id" },
    firstName = firstName.orEmpty(),
    lastName = lastName.orEmpty(),
    phone = phone,
    email = email,
    avatarUrl = avatarUrl,
    description = description,
    followersCount = 0,
    followingCount = 0
)

fun UserEntity.toDomain(followersCount: Int = this.followersCount, followingCount: Int = this.followingCount) = User(
    id = id,
    firstName = firstName,
    lastName = lastName,
    phoneNumber = phone,
    email = email,
    avatarUrl = avatarUrl,
    description = description,
    followersCount = followersCount,
    followingCount = followingCount
)

fun UserEntity.toContact() = Contact(
    id = id,
    name = listOf(firstName, lastName).filter(String::isNotBlank).joinToString(" ").ifBlank { "Пользователь $id" },
    status = phone.orEmpty(),
    initials = (firstName.firstOrNull()?.toString().orEmpty() + lastName.firstOrNull()?.toString().orEmpty()).ifBlank { "?" }
)

fun EventDto.toEntity() = EventEntity(
    id = requireNotNull(id) { "Event response has no id" },
    title = title.orEmpty(),
    description = description.orEmpty(),
    authorId = authorId,
    startAtMillis = startDateTime.toEpochMillis(),
    endAtMillis = endDateTime?.toEpochMillis(),
    address = address,
    latitude = latitude,
    longitude = longitude,
    imageUrl = imageUrl,
    visibility = visibility.orEmpty(),
    participantCount = participantCount ?: 0
)

fun EventDto.toDomain() = toEntity().toDomain()

fun EventEntity.toDomain(authorName: String? = null, authorAvatarUrl: String? = null) = Event(
    id = id,
    title = title,
    description = description,
    authorId = authorId ?: 0L,
    authorName = authorName.orEmpty().ifBlank { authorId?.let { "Пользователь $it" } ?: "" },
    startAtMillis = startAtMillis,
    endAtMillis = endAtMillis ?: startAtMillis,
    location = address.orEmpty(),
    participantsCount = participantCount,
    visibility = visibility,
    imageUrl = imageUrl,
    latitude = latitude,
    longitude = longitude,
    authorAvatarUrl = authorAvatarUrl
)

fun CalendarEntryDto.toEvent(participantCount: Int = 0): Event? {
    val id = eventId ?: return null
    val start = startDateTime.toEpochMillis()
    return Event(
        id = id,
        title = title.orEmpty(),
        description = description.orEmpty(),
        authorId = authorId ?: 0L,
        authorName = authorId?.let { "Пользователь $it" } ?: "",
        startAtMillis = start,
        endAtMillis = endDateTime?.toEpochMillis()?.takeIf { it > 0 } ?: start,
        location = address.orEmpty(),
        participantsCount = participantCount,
        visibility = "",
        imageUrl = imageUrl
    )
}

fun NewsDto.toEntity() = NewsEntity(
    id = requireNotNull(id) { "News response has no id" },
    title = title.orEmpty(),
    content = content.orEmpty(),
    imageUrl = imageUrl,
    createdAtMillis = createdAt.toEpochMillis(),
    authorId = authorId,
    likesCount = likesCount ?: 0,
    commentsCount = commentsCount ?: 0
)

fun NewsEntity.toDomain(authorName: String? = null, authorAvatarUrl: String? = null, isLiked: Boolean = false) = News(
    id = id,
    title = title,
    description = content,
    author = authorName.orEmpty().ifBlank { authorId?.let { "Пользователь $it" } ?: "" },
    authorId = authorId ?: 0L,
    likes = likesCount,
    commentsCount = commentsCount,
    imageUrl = imageUrl,
    createdAtMillis = createdAtMillis,
    authorAvatarUrl = authorAvatarUrl,
    isLiked = isLiked
)

fun CommentDto.toEntity(defaultNewsId: Long) = CommentEntity(
    id = requireNotNull(id) { "Comment response has no id" },
    content = content.orEmpty(),
    createdAtMillis = createdAt.toEpochMillis(),
    authorId = authorId,
    newsId = newsId ?: defaultNewsId
)

fun CommentEntity.toDomain(authorName: String? = null, authorAvatarUrl: String? = null) = Comment(
    id = id,
    content = content,
    createdAtMillis = createdAtMillis,
    authorId = authorId ?: 0L,
    newsId = newsId,
    authorName = authorName.orEmpty().ifBlank { authorId?.let { "Пользователь $it" } ?: "" },
    authorAvatarUrl = authorAvatarUrl
)

fun ChatDto.toEntity() = ChatEntity(
    id = requireNotNull(id) { "Chat response has no id" },
    title = title,
    description = description,
    imageUrl = imageUrl,
    type = type.orEmpty(),
    createdAtMillis = createdAt.toEpochMillis(),
    creatorId = creatorId
)

fun ChatDto.toParticipants() = (memberIds ?: emptyList()).map { ChatParticipantEntity(requireNotNull(id), it) }

fun ChatDto.toDomain(titleOverride: String? = null, lastMessage: String = "") = Chat(
    id = requireNotNull(id),
    title = titleOverride ?: title.orEmpty().ifBlank { if (type == "GROUP") "Группа" else "Личный чат" },
    lastMessage = lastMessage,
    date = createdAt.toEpochMillis().toDisplayDate(),
    type = type.orEmpty(),
    memberIds = memberIds.orEmpty(),
    avatarUrl = imageUrl
)

fun ChatWithParticipants.toDomain(
    titleOverride: String? = null,
    lastMessage: String = "",
    avatarUrlOverride: String? = null
) = Chat(
    id = chat.id,
    title = titleOverride ?: chat.title.orEmpty().ifBlank { if (chat.type == "GROUP") "Группа" else "Личный чат" },
    lastMessage = lastMessage,
    date = chat.createdAtMillis.toDisplayDate(),
    type = chat.type,
    memberIds = participants.map { it.userId },
    avatarUrl = avatarUrlOverride ?: chat.imageUrl
)

fun MessageDto.toEntity(defaultChatId: Long) = MessageEntity(
    id = requireNotNull(id) { "Message response has no id" },
    content = content,
    attachmentUrl = attachmentUrl,
    createdAtMillis = createdAt.toEpochMillis(),
    chatId = chatId ?: defaultChatId,
    senderId = senderId
)

fun MessageEntity.toDomain() = Message(
    id = id,
    content = content.orEmpty(),
    attachmentUrl = attachmentUrl,
    createdAtMillis = createdAtMillis,
    chatId = chatId,
    senderId = senderId ?: 0L
)

private fun String?.toEpochMillis(): Long = this?.let { value ->
    runCatching { Instant.parse(value).toEpochMilli() }.getOrElse {
        runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrElse {
            runCatching {
                java.time.LocalDateTime.parse(value).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrDefault(0L)
        }
    }
} ?: 0L

private fun Long.toDisplayDate() = java.text.SimpleDateFormat("dd.MM", java.util.Locale.getDefault()).format(java.util.Date(this))
