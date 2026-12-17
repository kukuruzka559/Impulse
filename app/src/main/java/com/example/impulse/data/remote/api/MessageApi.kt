package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.MessageDto
import com.example.impulse.data.remote.dto.MessageRequestDto
import com.example.impulse.data.remote.dto.PageDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface MessageApi {
    @GET("api/chats/{id}/messages") suspend fun history(@Path("id") chatId: Long, @Query("page") page: Int = 0, @Query("size") size: Int = 100): PageDto<MessageDto>
    @POST("api/chats/{id}/messages") suspend fun send(@Path("id") chatId: Long, @Body request: MessageRequestDto): MessageDto
    @DELETE("api/chats/messages/{id}") suspend fun delete(@Path("id") messageId: Long)
}
