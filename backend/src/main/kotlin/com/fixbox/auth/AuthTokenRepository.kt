package com.fixbox.auth

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.UUID

interface AuthTokenRepository : JpaRepository<AuthTokenEntity, UUID> {
    fun findByTokenHashAndType(tokenHash: ByteArray, type: AuthTokenType): AuthTokenEntity?

    /** Marks every still-open token of that type as used, so only the newest one works. */
    @Modifying
    @Query(
        """update AuthTokenEntity t set t.usedAt = :now
           where t.userId = :userId and t.type = :type and t.usedAt is null""",
    )
    fun invalidateOpenTokens(userId: UUID, type: AuthTokenType, now: Instant): Int
}
