package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.EventDto
import com.example.impulse.data.remote.dto.EventRequestDto
import com.example.impulse.data.remote.dto.PageDto
import com.example.impulse.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.Part

interface EventApi {
    @GET("api/events") suspend fun list(@Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<EventDto>
    @GET("api/events/{id}") suspend fun get(@Path("id") id: Long): EventDto
    @POST("api/events") suspend fun create(@Body request: EventRequestDto): EventDto
    @Multipart
    @POST("api/events/{id}/cover")
    suspend fun uploadCover(@Path("id") id: Long, @Part file: MultipartBody.Part): EventDto
    @PUT("api/events/{id}") suspend fun update(@Path("id") id: Long, @Body request: EventRequestDto): EventDto
    @DELETE("api/events/{id}") suspend fun delete(@Path("id") id: Long)
    @POST("api/events/{id}/join") suspend fun join(@Path("id") id: Long)
    @DELETE("api/events/{id}/join") suspend fun leave(@Path("id") id: Long)
    @GET("api/events/users/{userId}") suspend fun authored(@Path("userId") userId: Long, @Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<EventDto>
    @GET("api/events/users/{userId}/joined") suspend fun joined(@Path("userId") userId: Long, @Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<EventDto>
}
