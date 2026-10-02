package com.fixbox.project

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.expense.ExpenseRepository
import com.fixbox.storage.ImageService
import com.fixbox.task.TaskItemRepository
import com.fixbox.task.TaskRepository
import com.fixbox.task.TaskStatus
import com.fixbox.user.UserRepository
import com.fixbox.user.toUserRef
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
    private val taskItems: TaskItemRepository,
    private val projectImages: ProjectImageRepository,
    private val expenses: ExpenseRepository,
    private val access: ProjectAccess,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(userId: UUID): List<ProjectSummary> {
        val rows = projects.findAllForUser(userId)
        if (rows.isEmpty()) return emptyList()
        val ids = rows.map { it.project.id }
        val openCounts = tasks.countOpenByProject(ids).associate { it.projectId to it.count }
        val mainImages = projectImages.findByProjectIdInAndSlot(ids, ImageSlot.MAIN).associateBy { it.projectId }
        return rows.map { (project, role) ->
            project.toSummary(role, openCounts[project.id] ?: 0, mainImages[project.id]?.let { images.urls(it.storageKey, it.thumbKey) })
        }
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

    /** Hard delete; rows cascade in the database, the image objects are deleted from storage after commit. */
    @Transactional
    fun delete(userId: UUID, projectId: UUID) {
        access.requireOwner(projectId, userId)
        val keys = projectImages.findByProjectId(projectId).flatMap { listOf(it.storageKey, it.thumbKey) }
        projects.delete(load(projectId))
        images.deleteAfterCommit(keys)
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
        val slots = projectImages.findByProjectId(project.id).associate { it.slot to images.urls(it.storageKey, it.thumbKey) }
        val imageUrls = ProjectImages(
            main = slots[ImageSlot.MAIN],
            exterior = slots[ImageSlot.EXTERIOR],
            interior = slots[ImageSlot.INTERIOR],
            engine = slots[ImageSlot.ENGINE],
        )
        return project.toDetail(
            myRole, owner.toUserRef(images), imageUrls, members.countByProjectId(project.id), taskCounts,
            expenses.sumAmount(project.id), taskItems.sumCompletedPartsCost(project.id),
        )
    }
}
