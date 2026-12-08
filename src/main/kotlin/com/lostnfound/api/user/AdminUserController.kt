package com.lostnfound.api.user

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/admin/users")
class AdminUserController(
    private val adminUserService: AdminUserService
) {

    @PatchMapping("/{id}/revoke")
    fun revokeAdminRole(
        @PathVariable("id") userId: Long
    ): ResponseEntity<AdminRoleResponse> {

        val user = adminUserService.revokeAdminRole(userId)

        val response = AdminRoleResponse(
            id = user.id,
            role = user.role,
            message = "User does not have admin privileges"
        )

        return ResponseEntity.ok(response)
    }
}

data class AdminRoleResponse(
    val id: Long,
    val role: UserRole,
    val message: String
)