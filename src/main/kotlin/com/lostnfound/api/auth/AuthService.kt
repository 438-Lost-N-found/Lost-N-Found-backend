
package com.lostnfound.api.auth

import com.lostnfound.api.user.User
import com.lostnfound.api.user.UserRepository
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

data class GitHubProfileResult(
    val user: User,
    val created: Boolean
)

@Service
class AuthService(
    private val supabaseAuthClient: SupabaseAuthClient,
    private val userRepository: UserRepository) {
    fun register(
        username: String,
        email: String,
        password: String

    ): User {

        val cleanUsername = username.trim()
        val cleanEmail = email.trim()

        if (userRepository.findByUsername(cleanUsername) != null) {
            throw IllegalArgumentException("Username is already taken.")
        }
        val response = supabaseAuthClient.register(
            cleanUsername,
            cleanEmail,
            password

        )

        val authUser = response["user"] as? Map<*, *> ?: throw IllegalStateException("Supabase did not return user information")
        val authUserId = authUser["id"] as? String ?: throw IllegalStateException("Supabase did not return a user ID")

        userRepository.createUser(
            username = cleanUsername,
            email = cleanEmail,
            displayName = cleanUsername,
            authUserId = UUID.fromString(authUserId)
        )

        return userRepository.findByUsername(cleanUsername)
            ?: throw IllegalStateException("User was not found after registration.")



    }

    fun login(username: String, password: String): Map<String, Any> {
        val cleanUsername = username.trim()
        val user = userRepository.findByUsername(cleanUsername)

            ?: throw IllegalArgumentException("Invalid username or password")

        return supabaseAuthClient.login(
            user.email,
            password
        )
    }

    fun createGitHubProfile(username: String, email: String, authUserId: UUID): GitHubProfileResult {
        userRepository.findByAuthUserId(authUserId)?.let {
            return GitHubProfileResult(it, created = false)
        }

        val cleanUsername = username.trim()
        val cleanEmail = email.trim()
        if (userRepository.findByUsername(cleanUsername) != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken.")
        }

        try {
            userRepository.createGitHubUser(
                username = cleanUsername,
                email = cleanEmail,
                displayName = cleanUsername,
                authUserId = authUserId
            )
        } catch (exception: DuplicateKeyException) {
            userRepository.findByAuthUserId(authUserId)?.let {
                return GitHubProfileResult(it, created = false)
            }
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "An account with this username or email already exists.",
                exception
            )
        }

        val user = userRepository.findByAuthUserId(authUserId)
            ?: throw IllegalStateException("User was not found after GitHub profile creation.")
        return GitHubProfileResult(user, created = true)
    }
}
