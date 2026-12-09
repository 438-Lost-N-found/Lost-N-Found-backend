package com.lostnfound.api.user

import com.lostnfound.api.config.AdminAuthorizationService
import com.lostnfound.api.config.SecurityConfig
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@WebMvcTest(
    controllers = [
        AdminStatusController::class,
        AdminUserController::class
    ]
)
@Import(
    SecurityConfig::class,
    AdminAuthorizationService::class,
    AdminUserService::class,
    AdminAccessRevocationHttpTest.RegularAccessTestController::class
)
class AdminAccessRevocationHttpTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var userRepository: UserRepository

    @MockitoBean
    private lateinit var jwtDecoder: JwtDecoder

    private val adminAAuthId = UUID.randomUUID()
    private val adminBAuthId = UUID.randomUUID()
    private val regularAuthId = UUID.randomUUID()

    private val adminAId = 1L
    private val adminBId = 2L
    private val regularId = 3L

    private val adminAToken = "admin-a-token"
    private val adminBToken = "admin-b-token"
    private val regularToken = "regular-user-token"

    private val statusEndpoint = "/api/v1/admin/status"

    private val revokeEndpoint =
        "/api/v1/admin/users/$adminBId/revoke"

    private val regularEndpoint = "/api/v1/test/authenticated"

    private lateinit var adminA: User
    private lateinit var adminB: User
    private lateinit var regularUser: User

    private fun createUser(
        id: Long,
        authUserId: UUID,
        role: UserRole
    ): User {
        return User(
            id = id,
            username = "user$id",
            email = "user$id@example.com",
            displayName = "User $id",
            authUserId = authUserId,
            role = role
        )
    }

    private fun createJwt(
        token: String,
        authUserId: UUID
    ): Jwt {
        return Jwt.withTokenValue(token)
            .header("alg", "RS256")
            .subject(authUserId.toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build()
    }

    @BeforeEach
    fun setUp() {

        adminA = createUser(
            adminAId,
            adminAAuthId,
            UserRole.ADMIN
        )

        adminB = createUser(
            adminBId,
            adminBAuthId,
            UserRole.ADMIN
        )

        regularUser = createUser(
            regularId,
            regularAuthId,
            UserRole.USER
        )

        `when`(jwtDecoder.decode(adminAToken))
            .thenReturn(
                createJwt(adminAToken, adminAAuthId)
            )

        `when`(jwtDecoder.decode(adminBToken))
            .thenReturn(
                createJwt(adminBToken, adminBAuthId)
            )

        `when`(jwtDecoder.decode(regularToken))
            .thenReturn(
                createJwt(regularToken, regularAuthId)
            )

        `when`(jwtDecoder.decode("invalid-token"))
            .thenThrow(
                BadJwtException("Invalid token")
            )

        `when`(
            userRepository.findByAuthUserId(adminAAuthId)
        ).thenAnswer {
            adminA
        }

        `when`(
            userRepository.findByAuthUserId(adminBAuthId)
        ).thenAnswer {
            adminB
        }

        `when`(
            userRepository.findByAuthUserId(regularAuthId)
        ).thenAnswer {
            regularUser
        }

        `when`(
            userRepository.findById(adminBId)
        ).thenAnswer {
            adminB
        }

        `when`(
            userRepository.revokeAdminRole(adminBId)
        ).thenAnswer {

            if (adminB.role == UserRole.ADMIN) {
                adminB = adminB.copy(
                    role = UserRole.USER
                )
                true
            } else {
                false
            }
        }
    }

    @Test
    fun `administrator can access admin status endpoint`() {

        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(
                jsonPath("$.message")
                    .value("Admin access granted")
            )
    }

    @Test
    fun `regular user receives forbidden on admin status endpoint`() {

        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $regularToken"
                )
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `unauthenticated user receives unauthorized`() {

        mockMvc.perform(
            get(statusEndpoint)
        )
            .andExpect(status().isUnauthorized)

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `invalid token receives unauthorized`() {

        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer invalid-token"
                )
        )
            .andExpect(status().isUnauthorized)

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `revoked administrator receives forbidden using same token`() {

        // Step 1: Admin B initially has admin access.
        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("ADMIN"))

        // Step 2: Admin A revokes Admin B's role.
        mockMvc.perform(
            patch(revokeEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(adminBId.toInt()))
            .andExpect(jsonPath("$.role").value("USER"))

        // Step 3: Admin B retries with the exact same token.
        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isForbidden)

        verify(userRepository, times(1))
            .revokeAdminRole(adminBId)

        verify(userRepository, times(2))
            .findByAuthUserId(adminBAuthId)

        verify(jwtDecoder, times(2))
            .decode(adminBToken)
    }

    @Test
    fun `revoked administrator cannot revoke another user`() {

        mockMvc.perform(
            patch(revokeEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("USER"))

        mockMvc.perform(
            patch("/api/v1/admin/users/$adminAId/revoke")
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isForbidden)

        verify(userRepository, never())
            .revokeAdminRole(adminAId)
    }

    @Test
    fun `revoked administrator retains regular authenticated access`() {

        // Confirm regular access before revocation.
        mockMvc.perform(
            get(regularEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(
                jsonPath("$.message")
                    .value("Authenticated access granted")
            )

        // Revoke Admin B's administrative privileges.
        mockMvc.perform(
            patch(revokeEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("USER"))

        // Confirm administrative access is denied.
        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isForbidden)

        // Confirm regular access remains available.
        mockMvc.perform(
            get(regularEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(
                jsonPath("$.message")
                    .value("Authenticated access granted")
            )
    }

    @Test
    fun `revoking one administrator does not affect another administrator`() {

        mockMvc.perform(
            patch(revokeEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("USER"))

        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminAToken"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("ADMIN"))

        mockMvc.perform(
            get(statusEndpoint)
                .header(
                    "Authorization",
                    "Bearer $adminBToken"
                )
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `regular authenticated endpoint rejects unauthenticated requests`() {

        mockMvc.perform(
            get(regularEndpoint)
        )
            .andExpect(status().isUnauthorized)
    }

    @RestController
    class RegularAccessTestController {

        @GetMapping("/api/v1/test/authenticated")
        fun authenticatedAccess(): Map<String, String> {
            return mapOf(
                "message" to "Authenticated access granted"
            )
        }
    }
}
