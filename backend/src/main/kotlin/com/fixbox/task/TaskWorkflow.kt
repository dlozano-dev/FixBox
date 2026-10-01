package com.fixbox.task

import com.fixbox.project.ProjectRole

/**
 * The task status machine (domain.md §9) and what a user may do with a task (domain.md §13).
 * Pure functions; services call them and nothing else decides a status.
 * FIX-030 has the readiness rule and `allowedActions`; FIX-031 adds item recalculation, FIX-040 the transitions.
 */
object TaskWorkflow {

    /** A task is ready when every item is available; a task with zero items is ready. */
    fun isReady(itemAvailability: Collection<Boolean>): Boolean = itemAvailability.all { it }

    /** Status of a task that was just created (it has no items yet). */
    fun initialStatus(): TaskStatus = if (isReady(emptyList())) TaskStatus.READY else TaskStatus.TODO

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
