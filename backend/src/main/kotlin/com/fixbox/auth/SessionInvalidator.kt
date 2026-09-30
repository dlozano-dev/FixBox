package com.fixbox.auth

import org.springframework.session.FindByIndexNameSessionRepository
import org.springframework.stereotype.Component
import java.util.UUID

/** Ends a user's sessions after a password change or reset (docs/domain.md §3). */
@Component
class SessionInvalidator(private val sessions: FindByIndexNameSessionRepository<*>) {

    /** Deletes every session of the user except [keepSessionId] (the caller's own session, if any). */
    fun invalidateOtherSessions(userId: UUID, keepSessionId: String?) {
        sessions.findByPrincipalName(userId.toString()).keys
            .filter { it != keepSessionId }
            .forEach(sessions::deleteById)
    }
}
