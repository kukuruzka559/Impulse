
package com.example.impulse.data.model


data class Event(
    val title: String,
    val description: String,
    val date: String,
    val time: String,
    val authorName: String,
    val authorAvatar: Int,
    val image: Int,
    val address: String,
    val participants: Int
)

data class UpcomingEvent(
    val date: String,
    val title: String,
    val time: String
)

