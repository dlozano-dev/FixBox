package com.fixbox.task

import com.fixbox.project.ProjectRole
import com.fixbox.user.UserRef
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** Create/update body (full object, docs/api.md §8). Title is trimmed; a blank description becomes null (D-39). */
data class TaskInput(
    val category: TaskCategory,
    @field:NotBlank @field:Size(max = 200)
    val title: String,
    @field:Size(max = DESCRIPTION_MAX_LENGTH)
    val description: String? = null,
    /** MEDIUM when missing. */
    val priority: TaskPriority? = null,
    @field:Min(1) @field:Max(MAX_ESTIMATED_DURATION_MINUTES)
    val estimatedDurationMinutes: Int? = null,
)

/** D-39: `description` is TEXT in the database; the API caps it. Estimates are at most one week. */
const val DESCRIPTION_MAX_LENGTH = 5000
const val MAX_ESTIMATED_DURATION_MINUTES = 10080L

/** Every open (not COMPLETED) task of the category, in the new order (D-39). */
data class ReorderTasksRequest(
    val category: TaskCategory,
    val taskIds: List<UUID>,
)

/**
 * Create/update body of a task item (full object, docs/api.md §8). Strings are trimmed and blank optional strings
 * become null; a missing `quantity` is 1 and a missing `available` is false, on PUT too (D-40).
 */
data class TaskItemInput(
    val type: TaskItemType,
    @field:NotBlank @field:Size(max = 200)
    val name: String,
    @field:DecimalMin(value = "0", inclusive = false) @field:Digits(integer = 8, fraction = 2)
    val quantity: BigDecimal? = null,
    @field:DecimalMin("0") @field:Digits(integer = 10, fraction = 2)
    val unitPrice: BigDecimal? = null,
    @field:Size(max = 2048)
    @field:Pattern(regexp = "^\\s*$|^\\s*(?i:https?)://\\S+\\s*$", message = "must be an http or https URL")
    val url: String? = null,
    @field:Size(max = DESCRIPTION_MAX_LENGTH)
    val notes: String? = null,
    val available: Boolean? = null,
)

/** Body of `PUT /task-items/{itemId}/available`. */
data class TaskItemAvailabilityRequest(
    val available: Boolean,
)

/** Body of `POST /tasks/{taskId}/schedule`: schedule or reschedule; past dates are allowed (domain.md §10). */
data class ScheduleTaskRequest(
    val startAt: Instant,
    @field:Min(MIN_SCHEDULE_DURATION_MINUTES) @field:Max(MAX_SCHEDULE_DURATION_MINUTES)
    val durationMinutes: Int,
)

const val MIN_SCHEDULE_DURATION_MINUTES = 15L
const val MAX_SCHEDULE_DURATION_MINUTES = 1440L

data class TaskSummary(
    val id: UUID,
    val projectId: UUID,
    val category: TaskCategory,
    val title: String,
    val priority: TaskPriority,
    val status: TaskStatus,
    val sortOrder: Int,
    val itemCount: Long,
    val availableItemCount: Long,
    val participants: List<UserRef>,
    val scheduledStartAt: Instant?,
    val scheduledDurationMinutes: Int?,
)

data class TaskItem(
    val id: UUID,
    val type: TaskItemType,
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal?,
    val url: String?,
    val notes: String?,
    val available: Boolean,
    val sortOrder: Int,
)

/** The car a task belongs to, as shown on the task detail. */
data class TaskProject(
    val id: UUID,
    val brand: String,
    val model: String,
    val colorHex: String?,
    val myRole: ProjectRole,
)

data class TaskDetail(
    val id: UUID,
    val projectId: UUID,
    val category: TaskCategory,
    val title: String,
    val priority: TaskPriority,
    val status: TaskStatus,
    val sortOrder: Int,
    val itemCount: Long,
    val availableItemCount: Long,
    val participants: List<UserRef>,
    val scheduledStartAt: Instant?,
    val scheduledDurationMinutes: Int?,
    val description: String?,
    val estimatedDurationMinutes: Int?,
    val items: List<TaskItem>,
    /** Σ quantity × unitPrice of PART items; informational only (domain.md §8). */
    val estimatedPartsCost: BigDecimal,
    val project: TaskProject,
    /** Computed for the current user; the UI shows buttons from it and never re-derives the rules. */
    val allowedActions: List<TaskAction>,
    val createdBy: UserRef,
    val createdAt: Instant,
    val updatedAt: Instant,
)
