
package com.lostnfound.api.auth

import com.lostnfound.api.user.User
import com.lostnfound.api.user.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.web.server.ResponseStatusException
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.util.UUID

class AuthServiceTest {

    private val supabaseAuthClient = mock(SupabaseAuthClient::class.java)
    private val userRepository = mock(UserRepository::class.java)
    private val authService = AuthService(supabaseAuthClient, userRepository)

    @Test
    fun `google login returns existing user`() {
        val authUserId = UUID.randomUUID()
        val existingUser = User(
            id = 1,
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId
        )

        `when`(supabaseAuthClient.getUser("google-token")).thenReturn(
            mapOf(
                "id" to authUserId.toString(),
                "email" to "test@example.com"
            )
        )
        `when`(userRepository.findByAuthUserId(authUserId)).thenReturn(existingUser)

        val result = authService.googleLogin("google-token")

        assertEquals(existingUser, result)

    }

    @Test
    fun `google login links existing email account`() {
        val authUserId = UUID.randomUUID()
        val existingUser = User(
            id = 2,
            username = "existinguser",
            email = "test@example.com",
            displayName = "Existing User",
            authUserId = null
        )
        val linkedUser = existingUser.copy(authUserId = authUserId)

        `when`(supabaseAuthClient.getUser("google-token")).thenReturn(
            mapOf(
                "id" to authUserId.toString(),
                "email" to "test@example.com",
                "email_confirmed_at" to "2026-12-02T10:00:00Z"
            )
        )
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(null)
            .thenReturn(linkedUser)
        `when`(userRepository.findByEmail("test@example.com")).thenReturn(existingUser)

        val result = authService.googleLogin("google-token")

        assertEquals(linkedUser, result)
        verify(userRepository).linkAuthUserId("test@example.com", authUserId)
    }

    @Test
    fun `google login creates new user`() {
        val authUserId = UUID.randomUUID()
        val newUser = User(
            id = 3,
            username = "newuser",
            email = "newuser@example.com",
            displayName = "New User",
            authUserId = authUserId
        )

        `when`(supabaseAuthClient.getUser("google-token")).thenReturn(
            mapOf(
                "id" to authUserId.toString(),
                "email" to "newuser@example.com",
                "user_metadata" to mapOf("full_name" to "New User")
            )
        )
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(null)
            .thenReturn(newUser)
        `when`(userRepository.findByEmail("newuser@example.com")).thenReturn(null)

        val result = authService.googleLogin("google-token")

        assertEquals(newUser, result)
        verify(userRepository).createUser(
            username = "newuser",
            email = "newuser@example.com",
            displayName = "New User",
            authUserId = authUserId,
            OAuthSignIn = "google"
        )
    }

    @Test
    fun `google login rejects unverified existing email`() {
        val authUserId = UUID.randomUUID()
        val existingUser = User(
            id = 4,
            username = "existinguser",
            email = "test@example.com",
            displayName = "Existing User",
            authUserId = null
        )

        `when`(supabaseAuthClient.getUser("google-token")).thenReturn(
            mapOf(
                "id" to authUserId.toString(),
                "email" to "test@example.com"
            )
        )
        `when`(userRepository.findByAuthUserId(authUserId)).thenReturn(null)
        `when`(userRepository.findByEmail("test@example.com")).thenReturn(existingUser)

        assertThrows(IllegalArgumentException::class.java) {
            authService.googleLogin("google-token")
        }

        verify(userRepository, never()).linkAuthUserId(
            "test@example.com",
            authUserId
        )
    }

    @Test
    fun `GitHub profile creation stores the authenticated Supabase identity`() {
        val authUserId = UUID.randomUUID()
        val savedUser = User(
            id = 4L,
            username = "octocat",
            email = "octocat@example.com",
            displayName = "octocat",
            authUserId = authUserId
        )
        `when`(userRepository.findByAuthUserId(authUserId))
            .thenReturn(null, savedUser)
        `when`(userRepository.findByUsername("octocat")).thenReturn(null)

        val result = authService.createGitHubProfile(
            " octocat ",
            "octocat@example.com",
            authUserId
        )

        assertEquals(savedUser, result.user)
        assertEquals(true, result.created)
        verify(userRepository).createGitHubUser(
            "octocat",
            "octocat@example.com",
            "octocat",
            authUserId
        )
    }

    @Test
    fun `GitHub profile creation is idempotent for an existing Supabase identity`() {
        val authUserId = UUID.randomUUID()
        val existingUser = User(
            id = 4L,
            username = "octocat",
            email = "octocat@example.com",
            displayName = "octocat",
            authUserId = authUserId
        )
        `when`(userRepository.findByAuthUserId(authUserId)).thenReturn(existingUser)

        val result = authService.createGitHubProfile(
            "another-name",
            "octocat@example.com",
            authUserId
        )

        assertEquals(existingUser, result.user)
        assertEquals(false, result.created)
        verify(userRepository, never()).createGitHubUser(
            "another-name",
            "octocat@example.com",
            "another-name",
            authUserId
        )
    }

    @Test
    fun `GitHub profile creation rejects a username already in use`() {
        val authUserId = UUID.randomUUID()
        val anotherUser = User(
            id = 5L,
            username = "octocat",
            email = "someone@example.com",
            displayName = "Someone",
            authUserId = UUID.randomUUID()
        )
        `when`(userRepository.findByAuthUserId(authUserId)).thenReturn(null)
        `when`(userRepository.findByUsername("octocat")).thenReturn(anotherUser)

        assertThrows(ResponseStatusException::class.java) {
            authService.createGitHubProfile(
                "octocat",
                "octocat@example.com",
                authUserId
            )
        }

        verify(userRepository, never()).createGitHubUser(
            "octocat",
            "octocat@example.com",
            "octocat",
            authUserId
        )
    }
}
