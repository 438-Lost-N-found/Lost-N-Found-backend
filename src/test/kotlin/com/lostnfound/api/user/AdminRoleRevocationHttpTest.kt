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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.time.Instant
import java.util.UUID

@WebMvcTest(AdminUserController::class)
@Import(
    SecurityConfig::class,
    AdminAuthorizationService::class,
    AdminUserService::class
)
class AdminRoleRevocationHttpTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var userRepository: UserRepository

    @MockitoBean
    private lateinit var jwtDecoder: JwtDecoder

    private val adminAuthId = UUID.randomUUID()
    private val regularAuthId = UUID.randomUUID()
    private val targetAuthId = UUID.randomUUID()

    private val adminId = 1L
    private val regularId = 2L
    private val targetId = 3L

    private val endpoint = "/api/v1/admin/users"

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
        val admin = createUser(
            adminId,
            adminAuthId,
            UserRole.ADMIN
        )

        val regularUser = createUser(
            regularId,
            regularAuthId,
            UserRole.USER
        )

        `when`(jwtDecoder.decode("admin-token"))
            .thenReturn(
                createJwt("admin-token", adminAuthId)
            )

        `when`(jwtDecoder.decode("regular-token"))
            .thenReturn(
                createJwt("regular-token", regularAuthId)
            )

        `when`(jwtDecoder.decode("invalid-token"))
            .thenThrow(
                BadJwtException("Invalid token")
            )

        `when`(
            userRepository.findByAuthUserId(adminAuthId)
        ).thenReturn(admin)

        `when`(
            userRepository.findByAuthUserId(regularAuthId)
        ).thenReturn(regularUser)
    }

    @Test
    fun `admin successfully revokes another admin role`() {
        val targetAdmin = createUser(
            targetId,
            targetAuthId,
            UserRole.ADMIN
        )

        val revokedUser = targetAdmin.copy(
            role = UserRole.USER
        )

        `when`(userRepository.findById(targetId))
            .thenReturn(targetAdmin, revokedUser)

        `when`(userRepository.revokeAdminRole(targetId))
            .thenReturn(true)

        mockMvc.perform(
            patch("$endpoint/$targetId/revoke")
                .header(
                    "Authorization",
                    "Bearer admin-token"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(3))
            .andExpect(jsonPath("$.role").value("USER"))
            .andExpect(
                jsonPath("$.message")
                    .value("User does not have admin privileges")
            )

        verify(userRepository, times(1))
            .revokeAdminRole(targetId)
    }

    @Test
    fun `admin can revoke an already regular user`() {
        val targetUser = createUser(
            targetId,
            targetAuthId,
            UserRole.USER
        )

        `when`(userRepository.findById(targetId))
            .thenReturn(targetUser)

        mockMvc.perform(
            patch("$endpoint/$targetId/revoke")
                .header(
                    "Authorization",
                    "Bearer admin-token"
                )
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.role").value("USER"))

        verify(userRepository, never())
            .revokeAdminRole(targetId)
    }

    @Test
    fun `regular user receives forbidden when attempting revocation`() {
        mockMvc.perform(
            patch("$endpoint/$targetId/revoke")
                .header(
                    "Authorization",
                    "Bearer regular-token"
                )
        )
            .andExpect(status().isForbidden)

        verify(userRepository, never())
            .findById(targetId)

        verify(userRepository, never())
            .revokeAdminRole(targetId)
    }

    @Test
    fun `unauthenticated request receives unauthorized`() {
        mockMvc.perform(
            patch("$endpoint/$targetId/revoke")
        )
            .andExpect(status().isUnauthorized)

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `invalid token receives unauthorized`() {
        mockMvc.perform(
            patch("$endpoint/$targetId/revoke")
                .header(
                    "Authorization",
                    "Bearer invalid-token"
                )
        )
            .andExpect(status().isUnauthorized)

        verifyNoInteractions(userRepository)
    }

    @Test
    fun `revoking nonexistent user returns not found`() {
        val nonexistentId = 999L

        `when`(
            userRepository.findById(nonexistentId)
        ).thenReturn(null)

        mockMvc.perform(
            patch("$endpoint/$nonexistentId/revoke")
                .header(
                    "Authorization",
                    "Bearer admin-token"
                )
        )
            .andExpect(status().isNotFound)

        verify(userRepository, never())
            .revokeAdminRole(nonexistentId)
    }

    @Test
    fun `invalid user ID returns bad request`() {
        mockMvc.perform(
            patch("$endpoint/invalid-id/revoke")
                .header(
                    "Authorization",
                    "Bearer admin-token"
                )
        )
            .andExpect(status().isBadRequest)

        verify(userRepository)
            .findByAuthUserId(adminAuthId)

        verifyNoMoreInteractions(userRepository)
    }
}