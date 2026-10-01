package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectRole
import java.time.Instant

/**
 * The task status machine (domain.md §9) and what a user may do with a task (domain.md §13).
 * Services call these functions and nothing else decides a status.
 * Readiness, item recalculation, the workflow transitions and `allowedActions` live here.
 * Transitions mutate the entity and throw `TASK_COMPLETED` on a completed task, `TASK_NOT_READY` when scheduling
 * a TODO task and `TASK_INVALID_TRANSITION` for anything else the machine does not allow (D-44).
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
                clearSchedule(task)
            }
            TaskStatus.IN_PROGRESS -> Unit
            TaskStatus.COMPLETED -> throw ApiException(ErrorCode.TASK_COMPLETED)
        }
    }

    /** READY → SCHEDULED, or reschedule a SCHEDULED task (the schedule is replaced, no history; domain.md §10). */
    fun schedule(task: TaskEntity, startAt: Instant, durationMinutes: Int) {
        when (task.status) {
            TaskStatus.READY, TaskStatus.SCHEDULED -> Unit
            TaskStatus.TODO -> throw ApiException(ErrorCode.TASK_NOT_READY)
            TaskStatus.IN_PROGRESS -> throw ApiException(ErrorCode.TASK_INVALID_TRANSITION)
            TaskStatus.COMPLETED -> throw ApiException(ErrorCode.TASK_COMPLETED)
        }
        task.status = TaskStatus.SCHEDULED
        task.scheduledStartAt = startAt
        task.scheduledDurationMinutes = durationMinutes
    }

    /** SCHEDULED → READY, schedule deleted. */
    fun unschedule(task: TaskEntity) {
        requireStatus(task, TaskStatus.SCHEDULED)
        task.status = TaskStatus.READY
        clearSchedule(task)
    }

    /** READY | SCHEDULED → IN_PROGRESS; an existing schedule is kept. */
    fun start(task: TaskEntity) {
        requireStatus(task, TaskStatus.READY, TaskStatus.SCHEDULED)
        task.status = TaskStatus.IN_PROGRESS
    }

    /** IN_PROGRESS → TODO or READY from the items, schedule deleted. [itemAvailability] = the task's items. */
    fun stop(task: TaskEntity, itemAvailability: Collection<Boolean>) {
        requireStatus(task, TaskStatus.IN_PROGRESS)
        task.status = if (isReady(itemAvailability)) TaskStatus.READY else TaskStatus.TODO
        clearSchedule(task)
    }

    /** IN_PROGRESS → COMPLETED (terminal), schedule cleared. */
    fun complete(task: TaskEntity) {
        requireStatus(task, TaskStatus.IN_PROGRESS)
        task.status = TaskStatus.COMPLETED
        clearSchedule(task)
    }

    private fun requireStatus(task: TaskEntity, vararg from: TaskStatus) {
        if (task.status == TaskStatus.COMPLETED) throw ApiException(ErrorCode.TASK_COMPLETED)
        if (task.status !in from) throw ApiException(ErrorCode.TASK_INVALID_TRANSITION)
    }

    private fun clearSchedule(task: TaskEntity) {
        task.scheduledStartAt = null
        task.scheduledDurationMinutes = null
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
