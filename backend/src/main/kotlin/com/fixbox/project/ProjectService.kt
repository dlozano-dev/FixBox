package com.fixbox.project

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Cars and their owner membership (domain.md §4, api.md §6). */
@Service
class ProjectService(
    private val projects: ProjectRepository,
    private val members: ProjectMemberRepository,
    private val users: UserRepository,
    private val access: ProjectAccess,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(userId: UUID): List<ProjectSummary> =
        projects.findAllForUser(userId).map { it.project.toSummary(it.role) }

    @Transactional
    fun create(userId: UUID, input: ProjectInput): ProjectDetail {
        val now = Instant.now(clock)
        val project = ProjectEntity(
            ownerId = userId,
            brand = "",
            model = "",
            year = input.year,
            fuelType = input.fuelType,
            createdAt = now,
            updatedAt = now,
        ).apply { updateFrom(input) }
        projects.save(project)
        members.save(ProjectMemberEntity(projectId = project.id, userId = userId, role = ProjectRole.OWNER, joinedAt = now))
        return detail(project, ProjectRole.OWNER)
    }

    @Transactional(readOnly = true)
    fun get(userId: UUID, projectId: UUID): ProjectDetail {
        val membership = access.requireMember(projectId, userId)
        return detail(load(projectId), membership.role)
    }

    @Transactional
    fun update(userId: UUID, projectId: UUID, input: ProjectInput): ProjectDetail {
        access.requireOwner(projectId, userId)
        val project = load(projectId)
        project.updateFrom(input)
        project.updatedAt = Instant.now(clock)
        return detail(project, ProjectRole.OWNER)
    }

    /** Hard delete; members (and later tasks, invitations, images, expenses) cascade in the database. */
    // TODO(FIX-060): delete the image objects from storage after commit.
    @Transactional
    fun delete(userId: UUID, projectId: UUID) {
        access.requireOwner(projectId, userId)
        projects.delete(load(projectId))
    }

    private fun load(projectId: UUID): ProjectEntity =
        projects.findById(projectId).orElseThrow { ApiException(ErrorCode.PROJECT_NOT_FOUND) }

    private fun detail(project: ProjectEntity, myRole: ProjectRole): ProjectDetail {
        val owner = users.findById(project.ownerId).orElseThrow { IllegalStateException("Owner of ${project.id} missing") }
        return project.toDetail(myRole, owner, members.countByProjectId(project.id))
    }
}
