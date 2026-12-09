package com.lostnfound.api.user

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/admin")
class AdminStatusController {

    @GetMapping("/status")
    fun getAdminStatus(): ResponseEntity<AdminStatusResponse> {

        val response = AdminStatusResponse(
            role = UserRole.ADMIN,
            message = "Admin access granted"
        )

        return ResponseEntity.ok(response)
    }
}

data class AdminStatusResponse(
    val role: UserRole,
    val message: String
)
