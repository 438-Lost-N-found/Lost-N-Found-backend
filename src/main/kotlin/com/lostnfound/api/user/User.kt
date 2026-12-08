package com.lostnfound.api.user

import java.util.UUID

data class User @JvmOverloads constructor(
    val id: Long,
    val username: String,
    val email: String,
    val displayName: String,
    val authUserId: UUID?,
    val role: UserRole = UserRole.USER
)