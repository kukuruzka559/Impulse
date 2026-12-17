package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.PageDto
import com.example.impulse.data.remote.dto.ProfileRequestDto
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

interface UserApi {
    @GET("api/users") suspend fun search(@Query("q") query: String = "", @Query("page") page: Int = 0, @Query("size") size: Int = 30): PageDto<UserDto>
    @GET("api/users/{id}") suspend fun get(@Path("id") id: Long): UserDto
    @PUT("api/users/me") suspend fun updateMe(@Body request: ProfileRequestDto): UserDto
    @Multipart
    @POST("api/users/me/avatar")
    suspend fun uploadAvatar(@Part file: MultipartBody.Part): UserDto
    @GET("api/users/{id}/followers") suspend fun followers(@Path("id") id: Long): List<UserDto>
    @GET("api/users/{id}/following") suspend fun following(@Path("id") id: Long): List<UserDto>
    @POST("api/users/{id}/follow") suspend fun follow(@Path("id") id: Long)
    @DELETE("api/users/{id}/follow") suspend fun unfollow(@Path("id") id: Long)
}
