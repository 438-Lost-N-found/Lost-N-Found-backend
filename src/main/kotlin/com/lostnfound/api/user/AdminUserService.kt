package com.lostnfound.api.user

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class AdminUserService(
    private val userRepository: UserRepository
) {

    @Transactional
    fun revokeAdminRole(userId: Long): User {

        val user = userRepository.findById(userId)
            ?: throw ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            )

        if (user.role == UserRole.USER) {
            return user
        }

        userRepository.revokeAdminRole(userId)

        return userRepository.findById(userId)
            ?: throw ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            )
    }
}