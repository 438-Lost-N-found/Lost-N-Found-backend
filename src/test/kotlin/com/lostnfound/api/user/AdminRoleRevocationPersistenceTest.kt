package com.lostnfound.api.user

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.SingleConnectionDataSource
import java.io.File
import java.util.UUID

class AdminRoleRevocationPersistenceTest {

    private lateinit var dataSource: SingleConnectionDataSource
    private lateinit var jdbcTemplate: JdbcTemplate
    private lateinit var userRepository: UserRepository
    private lateinit var adminUserService: AdminUserService

    private val authUserId = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        dataSource = SingleConnectionDataSource()

        dataSource.setDriverClassName("org.h2.Driver")

        dataSource.url =
            "jdbc:h2:mem:revocation-${UUID.randomUUID()};" +
                    "MODE=PostgreSQL"

        dataSource.username = "sa"
        dataSource.password = ""
        dataSource.setSuppressClose(true)

        jdbcTemplate = JdbcTemplate(dataSource)

        jdbcTemplate.execute(
            """
            CREATE TABLE public.users (
                id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                username VARCHAR(50),
                email VARCHAR(255) NOT NULL UNIQUE,
                display_name VARCHAR(100) NOT NULL,
                "OAuthSignIn" VARCHAR(30),
                auth_user_id UUID
            )
            """.trimIndent()
        )

        val migration = File(
            "database/migrations/003_add_user_roles.sql"
        ).readText().removePrefix("\uFEFF")

        jdbcTemplate.execute(migration)

        userRepository = UserRepository(jdbcTemplate)
        adminUserService = AdminUserService(userRepository)
    }

    @AfterEach
    fun tearDown() {
        if (::dataSource.isInitialized) {
            dataSource.destroy()
        }
    }

    private fun createUser(
        role: UserRole = UserRole.USER
    ): User {

        userRepository.createUser(
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId
        )

        jdbcTemplate.update(
            """
            UPDATE public.users
            SET role = ?
            WHERE auth_user_id = ?
            """.trimIndent(),
            role.name,
            authUserId
        )

        return requireNotNull(
            userRepository.findByAuthUserId(authUserId)
        )
    }

    @Test
    fun `repository finds user by database ID`() {
        val user = createUser(UserRole.ADMIN)

        val result = userRepository.findById(user.id)

        assertNotNull(result)
        assertEquals(user.id, result?.id)
        assertEquals(UserRole.ADMIN, result?.role)
        assertEquals(authUserId, result?.authUserId)
    }

    @Test
    fun `repository returns null for nonexistent user`() {
        assertNull(
            userRepository.findById(Long.MAX_VALUE)
        )
    }

    @Test
    fun `repository persists admin role revocation`() {
        val user = createUser(UserRole.ADMIN)

        assertTrue(
            userRepository.revokeAdminRole(user.id)
        )

        val updatedUser =
            userRepository.findById(user.id)

        assertEquals(
            UserRole.USER,
            updatedUser?.role
        )

        assertEquals(
            UserRole.USER,
            userRepository.findByAuthUserId(authUserId)?.role
        )
    }

    @Test
    fun `repository does not update regular user`() {
        val user = createUser(UserRole.USER)

        assertFalse(
            userRepository.revokeAdminRole(user.id)
        )

        assertEquals(
            UserRole.USER,
            userRepository.findById(user.id)?.role
        )
    }

    @Test
    fun `repository does not update nonexistent user`() {
        assertFalse(
            userRepository.revokeAdminRole(Long.MAX_VALUE)
        )
    }

    @Test
    fun `service revocation persists updated role`() {
        val user = createUser(UserRole.ADMIN)

        val result =
            adminUserService.revokeAdminRole(user.id)

        assertEquals(UserRole.USER, result.role)

        val persistedRole = jdbcTemplate.queryForObject(
            "SELECT role FROM public.users WHERE id = ?",
            String::class.java,
            user.id
        )

        assertEquals("USER", persistedRole)
    }

    @Test
    fun `revocation preserves existing user information`() {
        val originalUser = createUser(UserRole.ADMIN)

        val updatedUser =
            adminUserService.revokeAdminRole(originalUser.id)

        assertEquals(
            originalUser.copy(role = UserRole.USER),
            updatedUser
        )
    }

    @Test
    fun `repeated revocation preserves USER role`() {
        val user = createUser(UserRole.ADMIN)

        val firstResult =
            adminUserService.revokeAdminRole(user.id)

        val secondResult =
            adminUserService.revokeAdminRole(user.id)

        assertEquals(UserRole.USER, firstResult.role)
        assertEquals(UserRole.USER, secondResult.role)

        assertEquals(
            UserRole.USER,
            userRepository.findById(user.id)?.role
        )
    }
}