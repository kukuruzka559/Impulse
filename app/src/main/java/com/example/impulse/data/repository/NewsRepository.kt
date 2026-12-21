package com.example.impulse.data.repository

import androidx.room.withTransaction
import com.example.impulse.data.local.entity.LikeEntity
import com.example.impulse.data.local.source.ImpulseLocalDataSource
import com.example.impulse.data.mapper.toDomain
import com.example.impulse.data.mapper.toEntity
import com.example.impulse.data.remote.dto.CommentRequestDto
import com.example.impulse.data.remote.dto.NewsRequestDto
import com.example.impulse.data.remote.network.ApiError
import com.example.impulse.data.remote.network.apiRequest
import com.example.impulse.data.remote.source.ImpulseRemoteDataSource
import com.example.impulse.domain.model.Comment
import com.example.impulse.domain.model.News
import com.example.impulse.domain.model.NewsCreationResult
import com.google.gson.Gson
import okhttp3.MultipartBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class NewsRepository(
    private val remote: ImpulseRemoteDataSource,
    private val local: ImpulseLocalDataSource,
    private val auth: AuthRepository,
    private val gson: Gson
) {
    fun observeNews(authorId: Long? = null): Flow<List<News>> {
        val source = if (authorId == null) local.news.observeAll() else local.news.observeByAuthor(authorId)
        return combine(source, local.users.observeAll(), local.likes.observeAll(), auth.currentUser) { news, users, likes, currentUser ->
            val usersById = users.associateBy { it.id }
            val likedIds = likes.asSequence().filter { it.known && it.liked && it.userId == currentUser?.id }.map { it.newsId }.toSet()
            news.map { item ->
                val user = item.authorId?.let(usersById::get)
                item.toDomain(
                    authorName = user?.let { "${it.firstName} ${it.lastName}".trim() },
                    authorAvatarUrl = user?.avatarUrl,
                    isLiked = item.id in likedIds
                )
            }
        }
    }

    suspend fun refreshNews() {
        val entities = mutableListOf<com.example.impulse.data.local.entity.NewsEntity>()
        var page = 0
        do {
            val response = apiRequest(gson) { remote.news.list(page = page) }
            val items = response.content.orEmpty()
            entities.addAll(items.map { it.toEntity() })
            page++
            val hasMore = !items.isEmpty() && (response.totalPages?.let { page < it }
                ?: (response.last == false))
            if (!hasMore) break
        } while (true)
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            if (entities.isEmpty()) local.news.clear()
            else local.news.deleteExcept(entities.map { it.id })
            local.news.upsert(entities)
        }
    }

    suspend fun refreshAuthored(authorId: Long) {
        val response = apiRequest(gson) { remote.news.authored(authorId) }
        val entities = response.content.orEmpty().map { it.toEntity() }
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            local.news.upsert(entities)
        }
    }

    suspend fun create(request: NewsRequestDto, coverFile: MultipartBody.Part? = null): NewsCreationResult {
        var entity = apiRequest(gson) { remote.news.create(request) }.toEntity()
            .let { it.copy(authorId = it.authorId ?: auth.currentUser.value?.id) }
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.authorId))
            local.news.upsert(entity)
        }
        var coverUploadError: String? = null
        if (coverFile != null) {
            try {
                entity = apiRequest(gson) { remote.news.uploadCover(entity.id, coverFile) }.toEntity()
                    .let { it.copy(authorId = it.authorId ?: auth.currentUser.value?.id) }
                local.database.withTransaction {
                    local.ensureUsers(listOfNotNull(entity.authorId))
                    local.news.upsert(entity)
                }
            } catch (error: ApiError) {
                coverUploadError = error.message
            }
        }
        return NewsCreationResult(entity.toDomain(local.userName(entity.authorId)), coverUploadError)
    }

    suspend fun update(id: Long, request: NewsRequestDto, coverFile: MultipartBody.Part? = null): News {
        var entity = apiRequest(gson) { remote.news.update(id, request) }.toEntity()
        if (coverFile != null) entity = apiRequest(gson) { remote.news.uploadCover(id, coverFile) }.toEntity()
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.authorId))
            local.news.upsert(entity)
        }
        return entity.toDomain(local.userName(entity.authorId))
    }

    suspend fun delete(id: Long) {
        apiRequest(gson) { remote.news.delete(id) }
        local.news.delete(id)
    }

    suspend fun toggleLike(newsId: Long, userId: Long) {
        val previous = local.likes.get(newsId, userId)
        val shouldLike = previous?.known != true || !previous.liked
        if (shouldLike) {
            try {
                apiRequest(gson) { remote.news.like(newsId) }
            } catch (error: ApiError) {
                if (error.statusCode != 409) throw error
                local.likes.upsert(LikeEntity(newsId, userId, liked = true, known = true))
                return
            }
        } else {
            apiRequest(gson) { remote.news.unlike(newsId) }
        }

        local.database.withTransaction {
            val current = local.news.get(newsId)
            if (shouldLike) local.likes.upsert(LikeEntity(newsId, userId, liked = true, known = true))
            else local.likes.delete(newsId, userId)
            if (current != null) {
                local.news.upsert(current.copy(likesCount = (current.likesCount + if (shouldLike) 1 else -1).coerceAtLeast(0)))
            }
        }
    }

    fun observeComments(newsId: Long): Flow<List<Comment>> = combine(local.comments.observe(newsId), local.users.observeAll()) { comments, users ->
        val usersById = users.associateBy { it.id }
        comments.map { comment ->
            val author = comment.authorId?.let(usersById::get)
            comment.toDomain(
                authorName = author?.let { "${it.firstName} ${it.lastName}".trim() },
                authorAvatarUrl = author?.avatarUrl
            )
        }
    }

    suspend fun refreshComments(newsId: Long) {
        val entities = mutableListOf<com.example.impulse.data.local.entity.CommentEntity>()
        var page = 0
        do {
            val response = apiRequest(gson) { remote.news.comments(newsId, page = page, size = 50) }
            val items = response.content.orEmpty()
            entities.addAll(items.map { it.toEntity(newsId) })
            page++
            val hasMore = items.isNotEmpty() && (response.totalPages?.let { page < it }
                ?: (response.last == false))
            if (!hasMore) break
        } while (true)
        local.database.withTransaction {
            local.ensureUsers(entities.mapNotNull { it.authorId })
            local.comments.clearForNews(newsId)
            local.comments.upsert(entities)
        }
    }

    suspend fun addComment(newsId: Long, content: String): Comment {
        val entity = apiRequest(gson) { remote.news.comment(newsId, CommentRequestDto(content)) }.toEntity(newsId)
        local.database.withTransaction {
            local.ensureUsers(listOfNotNull(entity.authorId))
            local.comments.upsert(entity)
            local.news.get(newsId)?.let { local.news.upsert(it.copy(commentsCount = it.commentsCount + 1)) }
        }
        return entity.toDomain(local.userName(entity.authorId), local.users.get(entity.authorId ?: 0L)?.avatarUrl)
    }

    @Suppress("unused") // Операция нужна репозиторию, хотя интерфейс пока не предоставляет удаление комментария.
    suspend fun deleteComment(id: Long, newsId: Long) {
        apiRequest(gson) { remote.news.deleteComment(id) }
        local.database.withTransaction {
            local.comments.delete(id)
            local.news.get(newsId)?.let { local.news.upsert(it.copy(commentsCount = (it.commentsCount - 1).coerceAtLeast(0))) }
        }
    }
}
