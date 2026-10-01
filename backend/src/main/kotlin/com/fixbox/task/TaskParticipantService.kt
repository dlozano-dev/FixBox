package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectRole
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/**
 * Joining and leaving tasks (domain.md §11, api.md §8). Both are idempotent and do not touch the task's
 * `updatedAt` (D-41). Nobody removes other participants; [removeFromProject] is the cleanup when a member
 * leaves or is removed from the car (FIX-051).
 */
@Service
class TaskParticipantService(
    private val participants: TaskParticipantRepository,
    private val taskService: TaskService,
    private val clock: Clock,
) {

    /** Already a participant → no-op success. */
    @Transactional
    fun join(userId: UUID, taskId: UUID): TaskDetail {
        val (task, membership) = taskService.loadForMember(taskId, userId)
        requireOpen(task)
        if (!participants.existsByTaskIdAndUserId(task.id, userId)) {
            participants.save(TaskParticipantEntity(taskId = task.id, userId = userId, joinedAt = Instant.now(clock)))
        }
        return taskService.detail(task, taskService.loadProject(task.projectId), membership)
    }

    /** The owner always participates (`OWNER_CANNOT_LEAVE`); not a participant → no-op success. */
    @Transactional
    fun leave(userId: UUID, taskId: UUID): TaskDetail {
        val (task, membership) = taskService.loadForMember(taskId, userId)
        requireOpen(task)
        if (membership.role == ProjectRole.OWNER) throw ApiException(ErrorCode.OWNER_CANNOT_LEAVE)
        participants.deleteByTaskIdAndUserId(task.id, userId)
        return taskService.detail(task, taskService.loadProject(task.projectId), membership)
    }

    /** Deletes the user's participations in every task of the car, completed ones included (domain.md §6). */
    @Transactional
    fun removeFromProject(projectId: UUID, userId: UUID) {
        participants.deleteByProjectAndUser(projectId, userId)
    }

    private fun requireOpen(task: TaskEntity) {
        if (task.status == TaskStatus.COMPLETED) throw ApiException(ErrorCode.TASK_COMPLETED)
    }
}
