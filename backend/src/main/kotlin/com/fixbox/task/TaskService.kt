package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.web.PageResponse
import com.fixbox.common.web.toPageResponse
import com.fixbox.project.ProjectAccess
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.storage.ImageService
import com.fixbox.user.UserRepository
import com.fixbox.user.toUserRef
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Task CRUD, list and reorder (domain.md §7 §11, api.md §8). */
@Service
class TaskService(
    private val tasks: TaskRepository,
    private val items: TaskItemRepository,
    private val participants: TaskParticipantRepository,
    private val projects: ProjectRepository,
    private val users: UserRepository,
    private val access: ProjectAccess,
    private val images: ImageService,
    private val clock: Clock,
) {

    /** Default (no status filter) = every status except COMPLETED; only COMPLETED is ordered by `updatedAt desc`. */
    @Transactional(readOnly = true)
    fun list(
        userId: UUID,
        projectId: UUID,
        category: TaskCategory?,
        statuses: Collection<TaskStatus>?,
        page: Int,
        size: Int,
    ): PageResponse<TaskSummary> {
        access.requireMember(projectId, userId)
        val filter = statuses?.toSet()?.ifEmpty { null } ?: OPEN_STATUSES
        val pageable = PageRequest.of(page, size)
        val result = if (filter == setOf(TaskStatus.COMPLETED)) {
            tasks.findForListByUpdatedAt(projectId, category, filter, pageable)
        } else {
            tasks.findForList(projectId, category, filter, pageable)
        }
        val ids = result.content.map { it.id }
        if (ids.isEmpty()) return result.toPageResponse(emptyList())

        val counts = items.countByTask(ids).associateBy { it.taskId }
        val people = participants.findWithUsers(ids).groupBy({ it.taskId }, { it.user.toUserRef(images) })
        return result.toPageResponse(result.content.map { it.toSummary(counts[it.id], people[it.id].orEmpty()) })
    }

    /** Appends to the end of the category; the owner and a MEMBER creator become participants (domain.md §11). */
    @Transactional
    fun create(userId: UUID, projectId: UUID, input: TaskInput): TaskDetail {
        val membership = access.requireMember(projectId, userId)
        val project = loadProject(projectId)
        val now = Instant.now(clock)
        val task = TaskEntity(
            projectId = projectId,
            category = input.category,
            title = "",
            status = TaskWorkflow.initialStatus(),
            sortOrder = nextSortOrder(projectId, input.category),
            createdBy = userId,
            createdAt = now,
            updatedAt = now,
        ).apply { updateFrom(input) }
        tasks.save(task)
        participants.save(TaskParticipantEntity(taskId = task.id, userId = project.ownerId, joinedAt = now))
        if (userId != project.ownerId) {
            participants.save(TaskParticipantEntity(taskId = task.id, userId = userId, joinedAt = now))
        }
        return detail(task, project, membership)
    }

    @Transactional(readOnly = true)
    fun get(userId: UUID, taskId: UUID): TaskDetail {
        val (task, membership) = loadForMember(taskId, userId)
        return detail(task, loadProject(task.projectId), membership)
    }

    /** Full update; moving to another category appends the task to the end of that category. */
    @Transactional
    fun update(userId: UUID, taskId: UUID, input: TaskInput): TaskDetail {
        val (task, membership) = loadForMember(taskId, userId)
        if (task.status == TaskStatus.COMPLETED) throw ApiException(ErrorCode.TASK_COMPLETED)
        if (input.category != task.category) {
            task.sortOrder = nextSortOrder(task.projectId, input.category)
            task.category = input.category
        }
        task.updateFrom(input)
        task.updatedAt = Instant.now(clock)
        return detail(task, loadProject(task.projectId), membership)
    }

    /** Owner only, completed tasks included. Items and participants cascade in the database. */
    @Transactional
    fun delete(userId: UUID, taskId: UUID) {
        val (task, membership) = loadForMember(taskId, userId)
        if (membership.role != ProjectRole.OWNER) throw ApiException(ErrorCode.PROJECT_OWNER_REQUIRED)
        tasks.delete(task)
    }

    /** [ReorderTasksRequest.taskIds] must hold every open task of the category exactly once (D-39). */
    @Transactional
    fun reorder(userId: UUID, projectId: UUID, request: ReorderTasksRequest) {
        access.requireMember(projectId, userId)
        val open = tasks.findByProjectIdAndCategoryAndStatusNot(projectId, request.category, TaskStatus.COMPLETED)
            .associateBy { it.id }
        if (request.taskIds.size != open.size || request.taskIds.toSet() != open.keys) {
            throw ApiException(
                ErrorCode.VALIDATION_ERROR,
                details = mapOf("taskIds" to "must list every open task of the category exactly once"),
            )
        }
        request.taskIds.forEachIndexed { index, id -> open.getValue(id).sortOrder = index }
    }

    /** Non-members get TASK_NOT_FOUND, like for a missing task, so the task's existence is not revealed (D-39). */
    internal fun loadForMember(taskId: UUID, userId: UUID): Pair<TaskEntity, ProjectMemberEntity> {
        val task = tasks.findById(taskId).orElse(null)
        val membership = task?.let { access.findMember(it.projectId, userId) }
            ?: throw ApiException(ErrorCode.TASK_NOT_FOUND)
        return task to membership
    }

    internal fun loadProject(projectId: UUID): ProjectEntity =
        projects.findById(projectId).orElseThrow { ApiException(ErrorCode.PROJECT_NOT_FOUND) }

    private fun nextSortOrder(projectId: UUID, category: TaskCategory): Int =
        (tasks.findMaxSortOrder(projectId, category) ?: -1) + 1

    internal fun detail(task: TaskEntity, project: ProjectEntity, membership: ProjectMemberEntity): TaskDetail {
        val people = participants.findWithUsers(listOf(task.id)).map { it.user }
        val creator = users.findById(task.createdBy).orElseThrow { IllegalStateException("Creator of ${task.id} missing") }
        val isParticipant = people.any { it.id == membership.userId }
        return task.toDetail(
            project = project,
            myRole = membership.role,
            items = items.findForTask(task.id),
            participants = people.map { it.toUserRef(images) },
            createdBy = creator.toUserRef(images),
            allowedActions = TaskWorkflow.allowedActions(task.status, membership.role, isParticipant),
        )
    }

    private companion object {
        val OPEN_STATUSES = TaskStatus.entries.toSet() - TaskStatus.COMPLETED
    }
}
