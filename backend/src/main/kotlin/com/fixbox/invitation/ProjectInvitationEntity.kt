package com.fixbox.invitation

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** A reusable invitation link to a car (docs/database.md `project_invitations`, domain.md §6). */
@Entity
@Table(name = "project_invitations")
class ProjectInvitationEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "project_id", nullable = false, updatable = false)
    val projectId: UUID,

    @Column(name = "created_by", nullable = false, updatable = false)
    val createdBy: UUID,

    // Fixed-length BINARY(32), not the VARBINARY Hibernate assumes for byte arrays.
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "token_hash", nullable = false, unique = true, length = 32, updatable = false)
    val tokenHash: ByteArray,

    @Column(name = "expires_at", nullable = false, updatable = false)
    val expiresAt: Instant,

    @Column(name = "revoked_at")
    var revokedAt: Instant? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,
) {
    fun isActive(now: Instant): Boolean = revokedAt == null && expiresAt.isAfter(now)

    companion object {
        /** Links stay usable for 7 days unless revoked (D-27). */
        val LIFETIME: Duration = Duration.ofDays(7)
    }
}
