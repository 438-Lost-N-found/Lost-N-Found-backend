
package com.lostnfound.api.auth

import com.lostnfound.api.user.User
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import org.springframework.security.oauth2.jwt.Jwt
import java.util.UUID

class AuthControllerTest {

    private val authService = mock(AuthService::class.java)

    private val authController = AuthController(authService)

    @Test
    fun `register creates a new user`() {
        val expectedUser = User(
            id = 1L,
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = UUID.randomUUID()
        )

        `when`(
            authService.register(
                username = "testuser",
                email = "test@example.com",
                password = "password123"
            )
        ).thenReturn(expectedUser)

        val result = authController.register(
            RegisterRequest(
                username = "testuser",
                email = "test@example.com",
                password = "password123"
            )
        )

        assertEquals(expectedUser, result)

        verify(authService).register(
            username = "testuser",
            email = "test@example.com",
            password = "password123"
        )
    }

    @Test
    fun `login returns authentication response`() {
        val expectedResponse = mapOf<String, Any>(
            "access_token" to "test-token"
        )

        `when`(
            authService.login(
                username = "testuser",
                password = "password123"
            )
        ).thenReturn(expectedResponse)

        val result = authController.login(
            LoginRequest(
                username = "testuser",
                password = "password123"
            )
        )

        assertEquals(expectedResponse, result)

        verify(authService).login(
            username = "testuser",
            password = "password123"
        )
    }

    @Test
    fun `GitHub profile uses identity and email from the verified token`() {
        val authUserId = UUID.randomUUID()
        val jwt = Jwt.withTokenValue("verified-token")
            .header("alg", "RS256")
            .subject(authUserId.toString())
            .claim("email", "octocat@example.com")
            .claim(
                "app_metadata",
                mapOf("provider" to "github", "providers" to listOf("github"))
            )
            .build()
        val expectedUser = User(
            id = 1L,
            username = "octocat",
            email = "octocat@example.com",
            displayName = "octocat",
            authUserId = authUserId
        )
        `when`(
            authService.createGitHubProfile(
                "octocat",
                "octocat@example.com",
                authUserId
            )
        ).thenReturn(GitHubProfileResult(expectedUser, created = true))

        val result = authController.createGitHubProfile(
            GitHubProfileRequest("octocat"),
            jwt
        )

        assertEquals(HttpStatus.CREATED, result.statusCode)
        assertEquals(expectedUser, result.body)
        verify(authService).createGitHubProfile(
            "octocat",
            "octocat@example.com",
            authUserId
        )
    }

    @Test
    fun `GitHub profile rejects tokens without a GitHub provider`() {
        val jwt = Jwt.withTokenValue("verified-token")
            .header("alg", "RS256")
            .subject(UUID.randomUUID().toString())
            .claim("email", "user@example.com")
            .claim("app_metadata", mapOf("provider" to "email"))
            .build()

        val exception = org.junit.jupiter.api.Assertions.assertThrows(
            ResponseStatusException::class.java
        ) {
            authController.createGitHubProfile(
                GitHubProfileRequest("user"),
                jwt
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, exception.statusCode)
    }
}
