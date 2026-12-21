package com.example.impulse.data.remote.api

import com.google.gson.JsonObject
import retrofit2.http.GET
import retrofit2.http.Query

interface YandexGeocoderApi {
    @GET("1.x/")
    suspend fun geocode(
        @Query("apikey") apiKey: String,
        @Query("geocode") address: String,
        @Query("format") format: String = "json",
        @Query("results") results: Int = 1
    ): JsonObject
}
