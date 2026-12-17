package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.CommentDto
import com.example.impulse.data.remote.dto.CommentRequestDto
import com.example.impulse.data.remote.dto.NewsDto
import com.example.impulse.data.remote.dto.NewsRequestDto
import com.example.impulse.data.remote.dto.PageDto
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

interface NewsApi {
    @GET("api/news") suspend fun list(@Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<NewsDto>
    @GET("api/news/{id}") suspend fun get(@Path("id") id: Long): NewsDto
    @POST("api/news") suspend fun create(@Body request: NewsRequestDto): NewsDto
    @Multipart
    @POST("api/news/{id}/cover")
    suspend fun uploadCover(@Path("id") id: Long, @Part file: MultipartBody.Part): NewsDto
    @PUT("api/news/{id}") suspend fun update(@Path("id") id: Long, @Body request: NewsRequestDto): NewsDto
    @DELETE("api/news/{id}") suspend fun delete(@Path("id") id: Long)
    @POST("api/news/{id}/likes") suspend fun like(@Path("id") id: Long)
    @DELETE("api/news/{id}/likes") suspend fun unlike(@Path("id") id: Long)
    @GET("api/news/{id}/comments") suspend fun comments(@Path("id") id: Long, @Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<CommentDto>
    @POST("api/news/{id}/comments") suspend fun comment(@Path("id") id: Long, @Body request: CommentRequestDto): CommentDto
    @DELETE("api/news/comments/{id}") suspend fun deleteComment(@Path("id") id: Long)
    @GET("api/news/users/{id}") suspend fun authored(@Path("id") id: Long, @Query("page") page: Int = 0, @Query("size") size: Int = 50): PageDto<NewsDto>
}
