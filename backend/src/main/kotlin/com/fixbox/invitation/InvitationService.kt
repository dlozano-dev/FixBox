package com.fixbox.invitation

import com.fixbox.auth.RateLimit
import com.fixbox.auth.RateLimiter
import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.security.SecureTokens
import com.fixbox.config.FixboxProperties
import com.fixbox.project.ImageSlot
import com.fixbox.project.ProjectAccess
import com.fixbox.project.ProjectImageRepository
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.storage.ImageService
import com.fixbox.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.util.UriComponentsBuilder
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Invitation links to a car (domain.md §6, api.md §7, D-48). */
@Service
class InvitationService(
    private val invitations: ProjectInvitationRepository,
    private val projects: ProjectRepository,
    private val members: ProjectMemberRepository,
    private val users: UserRepository,
    private val access: ProjectAccess,
    private val rateLimiter: RateLimiter,
    private val properties: FixboxProperties,
    private val projectImages: ProjectImageRepository,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun listActive(userId: UUID, projectId: UUID): List<InvitationSummary> {
        access.requireOwner(projectId, userId)
        return invitations.findActive(projectId, Instant.now(clock)).map { it.toSummary() }
    }

    @Transactional
    fun create(userId: UUID, projectId: UUID): CreatedInvitation {
        access.requireOwner(projectId, userId)
        val now = Instant.now(clock)
        val token = SecureTokens.generate()
        val invitation = invitations.save(
            ProjectInvitationEntity(
                projectId = projectId,
                createdBy = userId,
                tokenHash = SecureTokens.hash(token),
                expiresAt = now.plus(ProjectInvitationEntity.LIFETIME),
                createdAt = now,
            ),
        )
        return CreatedInvitation(id = invitation.id, url = link(token), expiresAt = invitation.expiresAt)
    }

    /** Idempotent: a link of this car that is already revoked keeps its first `revokedAt`; an expired one is revoked too. */
    @Transactional
    fun revoke(userId: UUID, projectId: UUID, invitationId: UUID) {
        access.requireOwner(projectId, userId)
        val invitation = invitations.findByIdAndProjectId(invitationId, projectId)
            ?: throw ApiException(ErrorCode.INVITATION_NOT_FOUND)
        if (invitation.revokedAt == null) invitation.revokedAt = Instant.now(clock)
    }

    /** Public: [userId] is null for logged-out callers, who get `alreadyMember = null`. */
    @Transactional(readOnly = true)
    fun preview(token: String, userId: UUID?): InvitationPreview {
        val invitation = loadUsable(token)
        val project = projects.findById(invitation.projectId)
            .orElseThrow { IllegalStateException("Car of invitation ${invitation.id} missing") }
        val owner = users.findById(project.ownerId)
            .orElseThrow { IllegalStateException("Owner of ${project.id} missing") }
        return InvitationPreview(
            project = InvitationProject(
                brand = project.brand,
                model = project.model,
                year = project.year,
                mainImageThumbUrl = projectImages.findByProjectIdAndSlot(project.id, ImageSlot.MAIN)
                    ?.let { images.signedUrl(it.thumbKey) },
            ),
            owner = InvitationOwner(username = owner.username),
            expiresAt = invitation.expiresAt,
            alreadyMember = userId?.let { access.findMember(project.id, it) != null },
        )
    }

    /** Creates a MEMBER membership; a no-op success when the caller is already a member (owner included). */
    @Transactional
    fun accept(token: String, userId: UUID, clientIp: String): AcceptedInvitation {
        rateLimiter.check(RateLimit.INVITATION_ACCEPT, clientIp)
        val invitation = loadUsable(token)
        if (access.findMember(invitation.projectId, userId) == null) {
            members.save(
                ProjectMemberEntity(
                    projectId = invitation.projectId,
                    userId = userId,
                    role = ProjectRole.MEMBER,
                    joinedAt = Instant.now(clock),
                ),
            )
        }
        return AcceptedInvitation(projectId = invitation.projectId)
    }

    /** Unknown → INVITATION_NOT_FOUND; revoked wins over expired (D-48). */
    private fun loadUsable(token: String): ProjectInvitationEntity {
        val invitation = invitations.findByTokenHash(SecureTokens.hash(token))
            ?: throw ApiException(ErrorCode.INVITATION_NOT_FOUND)
        if (invitation.revokedAt != null) throw ApiException(ErrorCode.INVITATION_REVOKED)
        if (!invitation.isActive(Instant.now(clock))) throw ApiException(ErrorCode.INVITATION_EXPIRED)
        return invitation
    }

    /** Frontend route `/invite/:token` (product.md §5). */
    private fun link(token: String): String =
        UriComponentsBuilder.fromUriString(properties.appBaseUrl)
            .pathSegment("invite", token)
            .encode()
            .build()
            .toUriString()

    private fun ProjectInvitationEntity.toSummary() = InvitationSummary(id = id, createdAt = createdAt, expiresAt = expiresAt)
}
