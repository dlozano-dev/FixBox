package com.fixbox.project

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Authorization for everything that belongs to a car (docs/backend.md §4, domain.md §13).
 * Non-members get 404 so the car's existence is not revealed; members doing owner-only actions get 403.
 */
@Component
class ProjectAccess(private val members: ProjectMemberRepository) {

    fun requireMember(projectId: UUID, userId: UUID): ProjectMemberEntity =
        findMember(projectId, userId) ?: throw ApiException(ErrorCode.PROJECT_NOT_FOUND)

    /** For resources addressed by their own id (e.g. `/tasks/{id}`), which answer their own 404 to non-members. */
    fun findMember(projectId: UUID, userId: UUID): ProjectMemberEntity? =
        members.findByProjectIdAndUserId(projectId, userId)

    fun requireOwner(projectId: UUID, userId: UUID): ProjectMemberEntity =
        requireMember(projectId, userId).also {
            if (it.role != ProjectRole.OWNER) throw ApiException(ErrorCode.PROJECT_OWNER_REQUIRED)
        }
}
