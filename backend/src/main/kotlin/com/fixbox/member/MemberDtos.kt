package com.fixbox.member

import com.fixbox.project.ProjectRole
import com.fixbox.user.UserRef
import java.time.Instant

/** Item of `GET /projects/{id}/members` (docs/api.md §7). */
data class ProjectMember(
    val user: UserRef,
    val role: ProjectRole,
    val joinedAt: Instant,
)
