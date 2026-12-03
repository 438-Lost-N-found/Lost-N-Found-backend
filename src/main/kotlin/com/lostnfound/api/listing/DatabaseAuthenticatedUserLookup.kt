package com.lostnfound.api.listing

import com.lostnfound.api.user.UserRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class DatabaseAuthenticatedUserLookup(
    private val userRepository: UserRepository
) : AuthenticatedUserLookup {

    override fun findDatabaseUserId(supabaseUserId: UUID): Long? {
        return userRepository.findByAuthUserId(supabaseUserId)?.id
    }
}
