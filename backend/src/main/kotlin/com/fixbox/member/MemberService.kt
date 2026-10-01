package com.fixbox.member

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectAccess
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRole
import com.fixbox.storage.ImageService
import com.fixbox.task.TaskParticipantService
import com.fixbox.user.toUserRef
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Members of a car: list, remove, leave (domain.md §6, api.md §7, D-49). */
@Service
class MemberService(
    private val members: ProjectMemberRepository,
    private val access: ProjectAccess,
    private val participants: TaskParticipantService,
    private val images: ImageService,
) {

    @Transactional(readOnly = true)
    fun list(userId: UUID, projectId: UUID): List<ProjectMember> {
        access.requireMember(projectId, userId)
        return members.findWithUsers(projectId).map { (member, user) ->
            ProjectMember(user = user.toUserRef(images), role = member.role, joinedAt = member.joinedAt)
        }
    }

    /** Owner only; the target must be a MEMBER (the owner itself → `OWNER_CANNOT_LEAVE`). */
    @Transactional
    fun remove(userId: UUID, projectId: UUID, targetUserId: UUID) {
        access.requireOwner(projectId, userId)
        val target = access.findMember(projectId, targetUserId) ?: throw ApiException(ErrorCode.MEMBER_NOT_FOUND)
        delete(target)
    }

    @Transactional
    fun leave(userId: UUID, projectId: UUID) {
        delete(access.requireMember(projectId, userId))
    }

    /** Also drops the user's task participations in the car, in the same transaction (domain.md §6). */
    private fun delete(membership: ProjectMemberEntity) {
        if (membership.role == ProjectRole.OWNER) throw ApiException(ErrorCode.OWNER_CANNOT_LEAVE)
        participants.removeFromProject(membership.projectId, membership.userId)
        members.delete(membership)
    }
}
