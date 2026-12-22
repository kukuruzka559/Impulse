package com.example.impulse.data.remote.api

import com.example.impulse.data.remote.dto.CalendarEntryDto
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface CalendarApi {
    @GET("api/calendar") suspend fun list(): List<CalendarEntryDto>
    @POST("api/calendar/{eventId}") suspend fun add(@Path("eventId") eventId: Long): CalendarEntryDto
}
