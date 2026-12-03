
package com.lostnfound.api.user

import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.springframework.jdbc.core.JdbcTemplate
import java.util.UUID

class UserRepositoryTest {

    private val jdbcTemplate = mock(JdbcTemplate::class.java)
    private val userRepository = UserRepository(jdbcTemplate)

    @Test
    fun `createUser inserts a new user`() {
        val authUserId = UUID.randomUUID()

        userRepository.createUser(
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId
        )

        verify(jdbcTemplate).update(
            """
            INSERT INTO public.users (username, email, display_name, "OAuthSignIn", auth_user_id)
            VALUES (?, ?, ?, ?, ?)
            """.trimIndent(),
            "testuser",
            "test@example.com",
            "Test User",
            "email",
            authUserId
        )
    }

    @Test
    fun `linkAuthUserId updates user with Google account`() {
        val authUserId = UUID.randomUUID()

        userRepository.linkAuthUserId(
            email = "test@example.com",
            authUserId = authUserId
        )

        verify(jdbcTemplate).update(
            """
            UPDATE public.users
            SET auth_user_id = ?, "OAuthSignIn" = 'google'
            WHERE LOWER(email) = LOWER(?)
            """.trimIndent(),
            authUserId,
            "test@example.com"
        )
    }
}
