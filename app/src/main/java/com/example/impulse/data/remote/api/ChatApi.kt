package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.ChatDto
import com.example.impulse.data.remote.dto.ChatRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import com.example.impulse.data.remote.dto.ChatUpdateRequestDto
import retrofit2.http.Path
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.Part

interface ChatApi {
    @GET("api/chats") suspend fun list(): List<ChatDto>
    @GET("api/chats/{id}") suspend fun get(@Path("id") id: Long): ChatDto
    @POST("api/chats/private/{userId}") suspend fun privateChat(@Path("userId") userId: Long): ChatDto
    @POST("api/chats/groups") suspend fun createGroup(@Body request: ChatRequestDto): ChatDto
    @PUT("api/chats/{id}") suspend fun updateGroup(@Path("id") chatId: Long, @Body request: ChatUpdateRequestDto): ChatDto
    @Multipart
    @POST("api/chats/{id}/image") suspend fun uploadImage(@Path("id") chatId: Long, @Part file: MultipartBody.Part): ChatDto
    @POST("api/chats/{id}/members/{userId}") suspend fun addMember(@Path("id") chatId: Long, @Path("userId") userId: Long)
    @DELETE("api/chats/{id}/members/{userId}") suspend fun removeMember(@Path("id") chatId: Long, @Path("userId") userId: Long)
    @DELETE("api/chats/{id}/members/me") suspend fun leave(@Path("id") chatId: Long)
}
