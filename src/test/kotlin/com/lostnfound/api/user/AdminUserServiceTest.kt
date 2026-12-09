package com.lostnfound.api.user

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class AdminUserServiceTest {

    private val userRepository =
        mock(UserRepository::class.java)

    private val adminUserService =
        AdminUserService(userRepository)

    private val userId = 1L
    private val authUserId = UUID.randomUUID()

    private fun createUser(role: UserRole): User {
        return User(
            id = userId,
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId,
            role = role
        )
    }

    @Test
    fun `admin role is successfully revoked`() {
        val adminUser = createUser(UserRole.ADMIN)
        val regularUser = createUser(UserRole.USER)

        `when`(userRepository.findById(userId))
            .thenReturn(adminUser, regularUser)

        `when`(userRepository.revokeAdminRole(userId))
            .thenReturn(true)

        val result =
            adminUserService.revokeAdminRole(userId)

        assertEquals(UserRole.USER, result.role)
        assertEquals(userId, result.id)
        assertEquals(authUserId, result.authUserId)

        verify(userRepository, times(2))
            .findById(userId)

        verify(userRepository, times(1))
            .revokeAdminRole(userId)
    }

    @Test
    fun `regular user remains USER when revocation is requested`() {
        val regularUser = createUser(UserRole.USER)

        `when`(userRepository.findById(userId))
            .thenReturn(regularUser)

        val result =
            adminUserService.revokeAdminRole(userId)

        assertEquals(UserRole.USER, result.role)

        verify(userRepository, never())
            .revokeAdminRole(userId)
    }

    @Test
    fun `nonexistent user returns not found`() {
        `when`(userRepository.findById(userId))
            .thenReturn(null)

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            adminUserService.revokeAdminRole(userId)
        }

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.statusCode
        )

        assertEquals(
            "User not found",
            exception.reason
        )

        verify(userRepository, never())
            .revokeAdminRole(userId)
    }

    @Test
    fun `repeated revocation requests are idempotent`() {
        val adminUser = createUser(UserRole.ADMIN)
        val regularUser = createUser(UserRole.USER)

        `when`(userRepository.findById(userId))
            .thenReturn(
                adminUser,
                regularUser,
                regularUser
            )

        `when`(userRepository.revokeAdminRole(userId))
            .thenReturn(true)

        val firstResult =
            adminUserService.revokeAdminRole(userId)

        val secondResult =
            adminUserService.revokeAdminRole(userId)

        assertEquals(UserRole.USER, firstResult.role)
        assertEquals(UserRole.USER, secondResult.role)

        verify(userRepository, times(1))
            .revokeAdminRole(userId)
    }

    @Test
    fun `user disappearing during revocation returns not found`() {
        val adminUser = createUser(UserRole.ADMIN)

        `when`(userRepository.findById(userId))
            .thenReturn(adminUser, null)

        `when`(userRepository.revokeAdminRole(userId))
            .thenReturn(false)

        val exception = assertThrows(
            ResponseStatusException::class.java
        ) {
            adminUserService.revokeAdminRole(userId)
        }

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.statusCode
        )

        verify(userRepository, times(1))
            .revokeAdminRole(userId)
    }
}