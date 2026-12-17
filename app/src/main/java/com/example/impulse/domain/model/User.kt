
package com.example.impulse.domain.model

data class User(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String?,
    val email: String? = null,
    val avatarUrl: String? = null,
    val description: String? = null,
    val followersCount: Int = 0,
    val followingCount: Int = 0
) {
    val fullName: String
        get() = "$firstName $lastName"
}
