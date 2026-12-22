package com.example.impulse.domain.model

data class GroupCreationResult(
    val chat: Chat,
    val imageUploadError: String? = null
)
