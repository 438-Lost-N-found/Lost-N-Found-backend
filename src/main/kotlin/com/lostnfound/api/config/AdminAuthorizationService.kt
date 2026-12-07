package com.lostnfound.api.config

import com.lostnfound.api.user.UserRepository
import com.lostnfound.api.user.UserRole
import org.springframework.security.core.Authentication
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class AdminAuthorizationService(
    private val userRepository: UserRepository
) {

    fun isAdmin(authentication: Authentication?): Boolean {
        if (authentication !is JwtAuthenticationToken ||
            !authentication.isAuthenticated
        ) {
            return false
        }

        val subject = authentication.token.subject
            ?: return false

        val authUserId = try {
            UUID.fromString(subject)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val user = userRepository.findByAuthUserId(authUserId)

        return user?.role == UserRole.ADMIN
    }
}
