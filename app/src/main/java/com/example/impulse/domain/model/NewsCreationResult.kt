package com.example.impulse.domain.model

data class NewsCreationResult(
    val news: News,
    val coverUploadError: String? = null
)
