package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.LoginRequestDto
import com.example.impulse.data.remote.dto.RegisterRequestDto
import com.example.impulse.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApi {
    @POST("api/auth/register") suspend fun register(@Body request: RegisterRequestDto): UserDto
    @POST("api/auth/login") suspend fun login(@Body request: LoginRequestDto): UserDto
    @POST("api/auth/logout") suspend fun logout()
    @GET("api/auth/me") suspend fun me(): UserDto
}
