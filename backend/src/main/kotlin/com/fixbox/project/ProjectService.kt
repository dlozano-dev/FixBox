package com.fixbox.project

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.task.TaskRepository
import com.fixbox.task.TaskStatus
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
    private val tasks: TaskRepository,
    private val access: ProjectAccess,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(userId: UUID): List<ProjectSummary> {
        val rows = projects.findAllForUser(userId)
        if (rows.isEmpty()) return emptyList()
        val openCounts = tasks.countOpenByProject(rows.map { it.project.id }).associate { it.projectId to it.count }
        return rows.map { it.project.toSummary(it.role, openCounts[it.project.id] ?: 0) }
    }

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

    /** Hard delete; members, tasks (and later invitations, images, expenses) cascade in the database. */
    // TODO(FIX-061): delete the image objects from storage after commit.
    @Transactional
    fun delete(userId: UUID, projectId: UUID) {
        access.requireOwner(projectId, userId)
        projects.delete(load(projectId))
    }

    private fun load(projectId: UUID): ProjectEntity =
        projects.findById(projectId).orElseThrow { ApiException(ErrorCode.PROJECT_NOT_FOUND) }

    private fun detail(project: ProjectEntity, myRole: ProjectRole): ProjectDetail {
        val owner = users.findById(project.ownerId).orElseThrow { IllegalStateException("Owner of ${project.id} missing") }
        val counts = tasks.countByStatus(project.id).associate { it.status to it.count }
        val taskCounts = TaskCounts(
            todo = counts[TaskStatus.TODO] ?: 0,
            ready = counts[TaskStatus.READY] ?: 0,
            scheduled = counts[TaskStatus.SCHEDULED] ?: 0,
            inProgress = counts[TaskStatus.IN_PROGRESS] ?: 0,
            completed = counts[TaskStatus.COMPLETED] ?: 0,
        )
        return project.toDetail(myRole, owner, members.countByProjectId(project.id), taskCounts)
    }
}
