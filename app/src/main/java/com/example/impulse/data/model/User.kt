
package com.example.impulse.data.model

data class User(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String,
    val avatar: Int,
    val description: String,

    val followers: List<User>,
    val following: List<User>,

    val events: List<Event>,
    val news: List<News>
) {
    val fullName: String
        get() = "$firstName $lastName"
}
