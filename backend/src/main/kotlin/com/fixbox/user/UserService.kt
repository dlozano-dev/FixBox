package com.fixbox.user

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** The logged-in user's own settings (docs/api.md §5). */
@Service
class UserService(
    private val users: UserRepository,
    private val clock: Clock,
) {

    @Transactional
    fun updateSettings(userId: UUID, request: UpdateSettingsRequest): CurrentUserDto {
        val user = users.findById(userId).orElseThrow { ApiException(ErrorCode.AUTHENTICATION_REQUIRED) }
        if (user.language != request.language) {
            user.language = request.language
            user.updatedAt = Instant.now(clock)
        }
        return user.toCurrentUser()
    }
}
