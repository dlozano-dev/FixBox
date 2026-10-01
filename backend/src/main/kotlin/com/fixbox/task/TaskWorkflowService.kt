package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/**
 * Schedule, unschedule, start, stop and complete (domain.md §9 §10, api.md §8 Workflow). Any member may (un)schedule;
 * only participants start, stop or complete. Every transition bumps the task's `updatedAt` (D-44).
 */
@Service
class TaskWorkflowService(
    private val items: TaskItemRepository,
    private val participants: TaskParticipantRepository,
    private val taskService: TaskService,
    private val clock: Clock,
) {

    @Transactional
    fun schedule(userId: UUID, taskId: UUID, request: ScheduleTaskRequest): TaskDetail =
        transition(userId, taskId) { TaskWorkflow.schedule(it, request.startAt, request.durationMinutes) }

    @Transactional
    fun unschedule(userId: UUID, taskId: UUID): TaskDetail =
        transition(userId, taskId) { TaskWorkflow.unschedule(it) }

    @Transactional
    fun start(userId: UUID, taskId: UUID): TaskDetail =
        transition(userId, taskId, participantOnly = true) { TaskWorkflow.start(it) }

    @Transactional
    fun stop(userId: UUID, taskId: UUID): TaskDetail =
        transition(userId, taskId, participantOnly = true) { task ->
            TaskWorkflow.stop(task, items.findForTask(task.id).map { it.available })
        }

    @Transactional
    fun complete(userId: UUID, taskId: UUID): TaskDetail =
        transition(userId, taskId, participantOnly = true) { TaskWorkflow.complete(it) }

    /** Order of checks (D-44): member (TASK_NOT_FOUND), completed, participant, then the transition itself. */
    private fun transition(
        userId: UUID,
        taskId: UUID,
        participantOnly: Boolean = false,
        change: (TaskEntity) -> Unit,
    ): TaskDetail {
        val (task, membership) = taskService.loadForMember(taskId, userId)
        if (task.status == TaskStatus.COMPLETED) throw ApiException(ErrorCode.TASK_COMPLETED)
        if (participantOnly && !participants.existsByTaskIdAndUserId(task.id, userId)) {
            throw ApiException(ErrorCode.TASK_PARTICIPANT_REQUIRED)
        }
        change(task)
        task.updatedAt = Instant.now(clock)
        return taskService.detail(task, taskService.loadProject(task.projectId), membership)
    }
}
