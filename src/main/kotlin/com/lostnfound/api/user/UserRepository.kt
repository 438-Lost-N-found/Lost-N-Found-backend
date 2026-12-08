package com.lostnfound.api.user

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class UserRepository(private val jdbcTemplate: JdbcTemplate) {

    fun createUser(
        username: String,
        email: String,
        displayName: String,
        authUserId: UUID,
        OAuthSignIn: String = "email"
    ) {
        val sql = """
            INSERT INTO public.users (username, email, display_name, "OAuthSignIn", auth_user_id)
            VALUES (?, ?, ?, ?, ?)
        """.trimIndent()

        jdbcTemplate.update(
            sql,
            username,
            email,
            displayName,
            OAuthSignIn,
            authUserId
        )
    }

    fun createGitHubUser(
        username: String,
        email: String,
        displayName: String,
        authUserId: UUID
    ) {
        val sql = """
            INSERT INTO public.users
                (username, email, display_name, "OAuthSignIn", auth_user_id)
            VALUES (?, ?, ?, 'github', ?)
        """.trimIndent()

        jdbcTemplate.update(
            sql,
            username,
            email,
            displayName,
            authUserId
        )
    }

    fun findByUsername(username: String): User? {
        val sql = """
            SELECT id, username, email, display_name, auth_user_id, role
            FROM public.users
            WHERE LOWER(username) = LOWER(?)
        """.trimIndent()

        val users = jdbcTemplate.query(sql, { rs, _ ->
            User(
                id = rs.getLong("id"),
                username = rs.getString("username"),
                email = rs.getString("email"),
                displayName = rs.getString("display_name"),
                authUserId = rs.getString("auth_user_id")
                    ?.let { UUID.fromString(it) },
                role = UserRole.valueOf(rs.getString("role"))
            )
        }, username)

        return users.firstOrNull()
    }

    fun findByAuthUserId(authUserId: UUID): User? {
        val sql = """
            SELECT id, username, email, display_name, auth_user_id, role
            FROM public.users
            WHERE auth_user_id = ?
        """.trimIndent()

        val users = jdbcTemplate.query(sql, { rs, _ ->
            User(
                id = rs.getLong("id"),
                username = rs.getString("username"),
                email = rs.getString("email"),
                displayName = rs.getString("display_name"),
                authUserId = UUID.fromString(
                    rs.getString("auth_user_id")
                ),
                role = UserRole.valueOf(rs.getString("role"))
            )
        }, authUserId)

        return users.firstOrNull()
    }

    fun findByEmail(email: String): User? {
        val sql = """
            SELECT id, username, email, display_name, auth_user_id, role
            FROM public.users
            WHERE LOWER(email) = LOWER(?)
        """.trimIndent()

        val users = jdbcTemplate.query(sql, { rs, _ ->
            User(
                id = rs.getLong("id"),
                username = rs.getString("username"),
                email = rs.getString("email"),
                displayName = rs.getString("display_name"),
                authUserId = rs.getString("auth_user_id")
                    ?.let { UUID.fromString(it) },
                role = UserRole.valueOf(rs.getString("role"))
            )
        }, email)

        return users.firstOrNull()
    }

    fun linkAuthUserId(email: String, authUserId: UUID) {
        val sql = """
            UPDATE public.users
            SET auth_user_id = ?, "OAuthSignIn" = 'google'
            WHERE LOWER(email) = LOWER(?)
        """.trimIndent()

        jdbcTemplate.update(sql, authUserId, email)
    }

    fun findById(id: Long): User? {
        val sql = """
            SELECT id, username, email, display_name, auth_user_id, role
            FROM public.users
            WHERE id = ?
        """.trimIndent()

        val users = jdbcTemplate.query(sql, { rs, _ ->
            User(
                id = rs.getLong("id"),
                username = rs.getString("username"),
                email = rs.getString("email"),
                displayName = rs.getString("display_name"),
                authUserId = rs.getString("auth_user_id")
                    ?.let { UUID.fromString(it) },
                role = UserRole.valueOf(rs.getString("role"))
            )
        }, id)

        return users.firstOrNull()
    }

    fun revokeAdminRole(userId: Long): Boolean {
        val sql = """
            UPDATE public.users
            SET role = 'USER'
            WHERE id = ?
            AND role = 'ADMIN'
        """.trimIndent()

        return jdbcTemplate.update(sql, userId) > 0
    }
}