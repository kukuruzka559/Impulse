package com.example.impulse.data.remote.dto

data class PageDto<T>(
    val content: List<T>? = null,
    val number: Int? = null,
    val size: Int? = null,
    val totalElements: Long? = null,
    val totalPages: Int? = null,
    val first: Boolean? = null,
    val last: Boolean? = null,
    val empty: Boolean? = null
)

data class UserDto(
    val id: Long? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val avatarUrl: String? = null,
    val description: String? = null
)

data class ProfileRequestDto(
    val firstName: String,
    val lastName: String,
    val email: String? = null,
    val avatarUrl: String? = null,
    val description: String? = null
)

data class RegisterRequestDto(
    val firstName: String,
    val lastName: String,
    val phone: String,
    val password: String,
    val email: String? = null
)

data class LoginRequestDto(val phone: String, val password: String)

data class EventRequestDto(
    val title: String,
    val description: String? = null,
    val startDateTime: String,
    val endDateTime: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val imageUrl: String? = null,
    val visibility: String
)

data class EventDto(
    val id: Long? = null,
    val title: String? = null,
    val description: String? = null,
    val startDateTime: String? = null,
    val endDateTime: String? = null,
    val address: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val imageUrl: String? = null,
    val visibility: String? = null,
    val authorId: Long? = null,
    val participantCount: Int? = null
)

data class CalendarEntryDto(
    val id: Long? = null,
    val eventId: Long? = null,
    val title: String? = null,
    val description: String? = null,
    val startDateTime: String? = null,
    val endDateTime: String? = null,
    val address: String? = null,
    val imageUrl: String? = null,
    val authorId: Long? = null
)

data class NewsRequestDto(val title: String, val content: String, val imageUrl: String? = null)

data class NewsDto(
    val id: Long? = null,
    val title: String? = null,
    val content: String? = null,
    val imageUrl: String? = null,
    val createdAt: String? = null,
    val authorId: Long? = null,
    val likesCount: Int? = null,
    val commentsCount: Int? = null
)

data class CommentRequestDto(val content: String)

data class CommentDto(
    val id: Long? = null,
    val content: String? = null,
    val createdAt: String? = null,
    val authorId: Long? = null,
    val newsId: Long? = null
)

data class MessageRequestDto(val content: String? = null, val attachmentUrl: String? = null)

data class MessageDto(
    val id: Long? = null,
    val content: String? = null,
    val attachmentUrl: String? = null,
    val createdAt: String? = null,
    val chatId: Long? = null,
    val senderId: Long? = null
)

data class ChatRequestDto(
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val memberIds: List<Long>
)

data class ChatDto(
    val id: Long? = null,
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val type: String? = null,
    val createdAt: String? = null,
    val creatorId: Long? = null,
    val memberIds: List<Long>? = null
)

data class ApiErrorDto(
    val timestamp: String? = null,
    val status: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val path: String? = null
)
