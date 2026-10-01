package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectRole

/**
 * The task status machine (domain.md §9) and what a user may do with a task (domain.md §13).
 * Services call these functions and nothing else decides a status.
 * Readiness, item recalculation and `allowedActions` live here; FIX-040 adds the workflow transitions.
 */
object TaskWorkflow {

    /** A task is ready when every item is available; a task with zero items is ready. */
    fun isReady(itemAvailability: Collection<Boolean>): Boolean = itemAvailability.all { it }

    /** Status of a task that was just created (it has no items yet). */
    fun initialStatus(): TaskStatus = if (isReady(emptyList())) TaskStatus.READY else TaskStatus.TODO

    /**
     * Recalculation after an item was created, updated or deleted (domain.md §9), in the caller's transaction.
     * TODO/READY follow readiness; SCHEDULED drops to TODO and loses its schedule when no longer ready;
     * IN_PROGRESS keeps its status; COMPLETED tasks reject item changes. [itemAvailability] = the task's items after the change.
     */
    fun recalculate(task: TaskEntity, itemAvailability: Collection<Boolean>) {
        val ready = isReady(itemAvailability)
        when (task.status) {
            TaskStatus.TODO, TaskStatus.READY -> task.status = if (ready) TaskStatus.READY else TaskStatus.TODO
            TaskStatus.SCHEDULED -> if (!ready) {
                task.status = TaskStatus.TODO
                task.scheduledStartAt = null
                task.scheduledDurationMinutes = null
            }
            TaskStatus.IN_PROGRESS -> Unit
            TaskStatus.COMPLETED -> throw ApiException(ErrorCode.TASK_COMPLETED)
        }
    }

    fun allowedActions(status: TaskStatus, role: ProjectRole, isParticipant: Boolean): List<TaskAction> {
        val isOwner = role == ProjectRole.OWNER
        val open = status != TaskStatus.COMPLETED
        return buildList {
            if (open) add(TaskAction.EDIT)
            if (isOwner) add(TaskAction.DELETE)
            if (status == TaskStatus.READY || status == TaskStatus.SCHEDULED) add(TaskAction.SCHEDULE)
            if (status == TaskStatus.SCHEDULED) add(TaskAction.UNSCHEDULE)
            if (isParticipant && (status == TaskStatus.READY || status == TaskStatus.SCHEDULED)) add(TaskAction.START)
            if (isParticipant && status == TaskStatus.IN_PROGRESS) {
                add(TaskAction.STOP)
                add(TaskAction.COMPLETE)
            }
            if (open && !isParticipant) add(TaskAction.JOIN)
            if (open && isParticipant && !isOwner) add(TaskAction.LEAVE)
        }
    }
}
