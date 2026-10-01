package com.fixbox.invitation

import java.time.Instant
import java.util.UUID

/** Item of `GET /projects/{id}/invitations` (active links only; the token is never shown again). */
data class InvitationSummary(
    val id: UUID,
    val createdAt: Instant,
    val expiresAt: Instant,
)

/** `POST /projects/{id}/invitations`: [url] carries the raw token and is returned only here. */
data class CreatedInvitation(
    val id: UUID,
    val url: String,
    val expiresAt: Instant,
)

/** Public `GET /invitations/{token}`. [alreadyMember] is null when the caller is not logged in. */
data class InvitationPreview(
    val project: InvitationProject,
    val owner: InvitationOwner,
    val expiresAt: Instant,
    val alreadyMember: Boolean?,
)

data class InvitationProject(
    val brand: String,
    val model: String,
    val year: Int,
    val mainImageThumbUrl: String?,
)

data class InvitationOwner(
    val username: String,
)

/** `POST /invitations/{token}/accept`. */
data class AcceptedInvitation(
    val projectId: UUID,
)
