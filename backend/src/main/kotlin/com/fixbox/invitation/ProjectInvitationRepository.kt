package com.fixbox.invitation

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.UUID

interface ProjectInvitationRepository : JpaRepository<ProjectInvitationEntity, UUID> {
    fun findByTokenHash(tokenHash: ByteArray): ProjectInvitationEntity?

    fun findByIdAndProjectId(id: UUID, projectId: UUID): ProjectInvitationEntity?

    /** Not revoked and not expired, newest first. */
    @Query(
        """
        select i from ProjectInvitationEntity i
        where i.projectId = :projectId and i.revokedAt is null and i.expiresAt > :now
        order by i.createdAt desc, i.id
        """,
    )
    fun findActive(projectId: UUID, now: Instant): List<ProjectInvitationEntity>
}
