package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectAccess
import com.fixbox.project.ProjectMemberEntity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/**
 * Task items (domain.md §8, api.md §8 Items). Every change recalculates the task status in the same
 * transaction (domain.md §9) and returns the full `TaskDetail`.
 */
@Service
class TaskItemService(
    private val tasks: TaskRepository,
    private val items: TaskItemRepository,
    private val taskService: TaskService,
    private val access: ProjectAccess,
    private val clock: Clock,
) {

    /** Appended to the end of its type (D-40). */
    @Transactional
    fun create(userId: UUID, taskId: UUID, input: TaskItemInput): TaskDetail {
        val (task, membership) = taskService.loadForMember(taskId, userId)
        requireOpen(task)
        val now = Instant.now(clock)
        items.save(
            TaskItemEntity(
                taskId = task.id,
                type = input.type,
                name = "",
                sortOrder = nextSortOrder(task.id, input.type),
                createdAt = now,
                updatedAt = now,
            ).apply { updateFrom(input) },
        )
        return afterChange(task, membership, now)
    }

    /** Full update; changing the type appends the item to the end of the new type (D-40). */
    @Transactional
    fun update(userId: UUID, itemId: UUID, input: TaskItemInput): TaskDetail {
        val (item, task, membership) = loadForMember(itemId, userId)
        requireOpen(task)
        if (input.type != item.type) {
            item.sortOrder = nextSortOrder(task.id, input.type)
            item.type = input.type
        }
        item.updateFrom(input)
        val now = Instant.now(clock)
        item.updatedAt = now
        return afterChange(task, membership, now)
    }

    @Transactional
    fun setAvailable(userId: UUID, itemId: UUID, available: Boolean): TaskDetail {
        val (item, task, membership) = loadForMember(itemId, userId)
        requireOpen(task)
        item.available = available
        val now = Instant.now(clock)
        item.updatedAt = now
        return afterChange(task, membership, now)
    }

    @Transactional
    fun delete(userId: UUID, itemId: UUID): TaskDetail {
        val (item, task, membership) = loadForMember(itemId, userId)
        requireOpen(task)
        items.delete(item)
        return afterChange(task, membership, Instant.now(clock))
    }

    /** Recalculates the status from the items as they are now; the query flushes the pending item change first. */
    private fun afterChange(task: TaskEntity, membership: ProjectMemberEntity, now: Instant): TaskDetail {
        TaskWorkflow.recalculate(task, items.findForTask(task.id).map { it.available })
        task.updatedAt = now
        return taskService.detail(task, taskService.loadProject(task.projectId), membership)
    }

    private fun requireOpen(task: TaskEntity) {
        if (task.status == TaskStatus.COMPLETED) throw ApiException(ErrorCode.TASK_COMPLETED)
    }

    /** Non-members get TASK_ITEM_NOT_FOUND, like for a missing item (D-40, same idea as D-39). */
    private fun loadForMember(itemId: UUID, userId: UUID): Triple<TaskItemEntity, TaskEntity, ProjectMemberEntity> {
        fun notFound() = ApiException(ErrorCode.TASK_ITEM_NOT_FOUND)
        val item = items.findById(itemId).orElseThrow(::notFound)
        val task = tasks.findById(item.taskId).orElseThrow(::notFound)
        val membership = access.findMember(task.projectId, userId) ?: throw notFound()
        return Triple(item, task, membership)
    }

    private fun nextSortOrder(taskId: UUID, type: TaskItemType): Int =
        (items.findMaxSortOrder(taskId, type) ?: -1) + 1
}
