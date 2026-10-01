package com.fixbox.calendar

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectAccess
import com.fixbox.task.TaskRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Calendar reads (docs/api.md §9, domain.md §10, D-45). Only tasks with a schedule (SCHEDULED / IN_PROGRESS) show up. */
@Service
class CalendarService(
    private val tasks: TaskRepository,
    private val projectAccess: ProjectAccess,
) {

    /** [projectId] null = every car the user is a member of. */
    @Transactional(readOnly = true)
    fun events(userId: UUID, projectId: UUID?, from: Instant, to: Instant): List<CalendarEvent> {
        if (projectId != null) projectAccess.requireMember(projectId, userId)
        validateRange(from, to)
        return tasks.findScheduledForUser(userId, projectId, from, to).map { (task, project) ->
            CalendarEvent(
                taskId = task.id,
                title = task.title,
                status = task.status,
                category = task.category,
                startAt = task.scheduledStartAt!!,
                durationMinutes = task.scheduledDurationMinutes!!,
                project = CalendarProject(project.id, project.brand, project.model, project.colorHex),
            )
        }
    }

    private fun validateRange(from: Instant, to: Instant) {
        val problem = when {
            !from.isBefore(to) -> "must be after from"
            Duration.between(from, to) > MAX_RANGE -> "range must not exceed $MAX_RANGE_DAYS days"
            else -> return
        }
        throw ApiException(ErrorCode.VALIDATION_ERROR, details = mapOf("to" to problem))
    }

    companion object {
        const val MAX_RANGE_DAYS = 62L
        private val MAX_RANGE: Duration = Duration.ofDays(MAX_RANGE_DAYS)
    }
}
