
package com.lostnfound.api.auth

import com.lostnfound.api.user.User
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String


)
data class LoginRequest(
    val username: String,
    val password: String
)

data class GitHubProfileRequest(
    @field:NotBlank
    @field:Size(max = 50)
    val username: String
)

@RestController
@RequestMapping("/api/auth")

class AuthController(private val authService: AuthService) {
    @PostMapping("/profile")
    fun createGitHubProfile(
        @Valid @RequestBody request: GitHubProfileRequest,
        @AuthenticationPrincipal jwt: Jwt
    ): ResponseEntity<User> {
        val appMetadata = jwt.getClaimAsMap("app_metadata") ?: emptyMap()
        val providers = appMetadata["providers"] as? Collection<*>
        if (appMetadata["provider"] != "github" && providers?.contains("github") != true) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "GitHub authentication is required")
        }

        val authUserId = try {
            UUID.fromString(jwt.subject)
        } catch (exception: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid authenticated user ID")
        }
        val email = jwt.getClaimAsString("email")
            ?.takeIf(String::isNotBlank)
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Supabase token does not contain an email")

        val result = authService.createGitHubProfile(request.username, email, authUserId)
        val status = if (result.created) HttpStatus.CREATED else HttpStatus.OK
        return ResponseEntity.status(status).body(result.user)
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody request: RegisterRequest): User {
        return authService.register(username = request.username, email = request.email, password = request.password)


    }
    @PostMapping("/login")
    fun login(@RequestBody request: LoginRequest): Map<String, Any> {
        return authService.login(username = request.username, password = request.password)
    }

    @PostMapping("/google")
    fun googleLogin(@RequestHeader("Authorization")authorization: String): User {
        if(!authorization.startsWith("Bearer ") ) {
            throw IllegalArgumentException("Missing or invalid access token")

        }

        val accessToken = authorization.removePrefix("Bearer ").trim()
        return authService.googleLogin(accessToken)
    }

    @GetMapping("profile")
    fun getOAuthProfile(@AuthenticationPrincipal jwt: Jwt): ResponseEntity<User> {
        val authUserId = try {
            UUID.fromString(jwt.subject)

        } catch (exception: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid authenticated user ID")
        }
        val user =authService.findOAuthProfile(authUserId)  ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(user)


    }

}
