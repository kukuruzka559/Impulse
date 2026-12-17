package com.example.impulse.domain.model

data class EventCreationResult(
    val event: Event,
    val coverUploadError: String? = null
)
