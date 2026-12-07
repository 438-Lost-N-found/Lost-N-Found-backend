package com.lostnfound.api.config

import com.lostnfound.api.user.User
import com.lostnfound.api.user.UserRepository
import com.lostnfound.api.user.UserRole
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID

class AdminAuthorizationServiceTest {

    private val userRepository = mock(UserRepository::class.java)

    private val authorizationService =
        AdminAuthorizationService(userRepository)

    private val authUserId = UUID.randomUUID()

    private fun createAuthentication(
        subject: String = authUserId.toString()
    ): JwtAuthenticationToken {
        val jwt = Jwt.withTokenValue("test-token")
            .header("alg", "RS256")
            .subject(subject)
            .build()

        return JwtAuthenticationToken(jwt, emptyList())
    }

    private fun createUser(role: UserRole): User {
        return User(
            id = 1L,
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId,
            role = role
        )
    }

    @Test
    fun `admin user is authorized`() {
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(createUser(UserRole.ADMIN))

        assertTrue(
            authorizationService.isAdmin(createAuthentication())
        )
    }

    @Test
    fun `regular user is denied admin access`() {
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(createUser(UserRole.USER))

        assertFalse(
            authorizationService.isAdmin(createAuthentication())
        )
    }

    @Test
    fun `unknown user is denied admin access`() {
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(null)

        assertFalse(
            authorizationService.isAdmin(createAuthentication())
        )
    }

    @Test
    fun `missing authentication is denied`() {
        assertFalse(authorizationService.isAdmin(null))

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `invalid UUID subject is denied`() {
        assertFalse(
            authorizationService.isAdmin(
                createAuthentication("invalid-uuid")
            )
        )

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `unauthenticated token is denied`() {
        val authentication = createAuthentication()
        authentication.isAuthenticated = false

        assertFalse(
            authorizationService.isAdmin(authentication)
        )

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `revoked admin loses access using the same token`() {
        val authentication = createAuthentication()

        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(
                createUser(UserRole.ADMIN),
                createUser(UserRole.USER)
            )

        assertTrue(
            authorizationService.isAdmin(authentication)
        )

        assertFalse(
            authorizationService.isAdmin(authentication)
        )

        verify(userRepository, times(2))
            .findByAuthUserId(authUserId)
    }

    @Test
    fun `missing JWT subject is denied`() {
        val jwt = Jwt.withTokenValue("test-token")
            .header("alg", "RS256")
            .claim("iss", "https://example.com")
            .build()

        val authentication =
            JwtAuthenticationToken(jwt, emptyList(), "test-user")

        assertFalse(
            authorizationService.isAdmin(authentication)
        )

        verifyNoInteractions(userRepository)
    }
}
