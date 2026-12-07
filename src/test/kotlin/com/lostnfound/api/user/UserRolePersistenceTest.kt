package com.lostnfound.api.user

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.SingleConnectionDataSource
import java.io.File
import java.util.UUID

class UserRolePersistenceTest {

    private lateinit var dataSource: SingleConnectionDataSource
    private lateinit var jdbcTemplate: JdbcTemplate
    private lateinit var userRepository: UserRepository

    private val authUserId = UUID.randomUUID()

    @BeforeEach
    fun setUp() {
        dataSource = SingleConnectionDataSource()

        dataSource.setDriverClassName("org.h2.Driver")
        dataSource.url =
            "jdbc:h2:mem:role-${UUID.randomUUID()};" +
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

        userRepository = UserRepository(jdbcTemplate)
    }

    @AfterEach
    fun tearDown() {
        if (::dataSource.isInitialized) {
            dataSource.destroy()
        }
    }

    private fun applyRoleMigration() {
        val migration = File(
            "database/migrations/003_add_user_roles.sql"
        ).readText().removePrefix("\uFEFF")

        jdbcTemplate.execute(migration)
    }

    private fun createUser() {
        userRepository.createUser(
            username = "testuser",
            email = "test@example.com",
            displayName = "Test User",
            authUserId = authUserId
        )
    }

    @Test
    fun `existing users receive USER role after migration`() {
        createUser()

        applyRoleMigration()

        val user = userRepository.findByAuthUserId(authUserId)

        assertEquals(UserRole.USER, user?.role)
    }

    @Test
    fun `new users receive USER role by default`() {
        applyRoleMigration()

        createUser()

        val user = userRepository.findByAuthUserId(authUserId)

        assertEquals(UserRole.USER, user?.role)
    }

    @Test
    fun `admin role is retrieved by all lookup methods`() {
        applyRoleMigration()

        createUser()

        jdbcTemplate.update(
            "UPDATE public.users SET role = ? WHERE auth_user_id = ?",
            "ADMIN",
            authUserId
        )

        assertEquals(
            UserRole.ADMIN,
            userRepository.findByAuthUserId(authUserId)?.role
        )

        assertEquals(
            UserRole.ADMIN,
            userRepository.findByUsername("testuser")?.role
        )

        assertEquals(
            UserRole.ADMIN,
            userRepository.findByEmail("test@example.com")?.role
        )
    }

    @Test
    fun `database rejects invalid roles`() {
        applyRoleMigration()

        createUser()

        assertThrows(DataIntegrityViolationException::class.java) {
            jdbcTemplate.update(
                "UPDATE public.users SET role = ? WHERE auth_user_id = ?",
                "INVALID",
                authUserId
            )
        }
    }

    @Test
    fun `database rejects null roles`() {
        applyRoleMigration()

        createUser()

        assertThrows(DataIntegrityViolationException::class.java) {
            jdbcTemplate.update(
                "UPDATE public.users SET role = NULL WHERE auth_user_id = ?",
                authUserId
            )
        }
    }

    @Test
    fun `repository retrieves updated role after revocation`() {
        applyRoleMigration()

        createUser()

        jdbcTemplate.update(
            "UPDATE public.users SET role = 'ADMIN' WHERE auth_user_id = ?",
            authUserId
        )

        assertEquals(
            UserRole.ADMIN,
            userRepository.findByAuthUserId(authUserId)?.role
        )

        jdbcTemplate.update(
            "UPDATE public.users SET role = 'USER' WHERE auth_user_id = ?",
            authUserId
        )

        assertEquals(
            UserRole.USER,
            userRepository.findByAuthUserId(authUserId)?.role
        )
    }
}
