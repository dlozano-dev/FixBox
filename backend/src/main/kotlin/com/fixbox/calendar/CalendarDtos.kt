package com.fixbox.calendar

import com.fixbox.task.TaskCategory
import com.fixbox.task.TaskStatus
import java.time.Instant
import java.util.UUID

/** A scheduled task on the calendar (docs/api.md §9). */
data class CalendarEvent(
    val taskId: UUID,
    val title: String,
    val status: TaskStatus,
    val category: TaskCategory,
    val startAt: Instant,
    val durationMinutes: Int,
    val project: CalendarProject,
)

data class CalendarProject(
    val id: UUID,
    val brand: String,
    val model: String,
    val colorHex: String?,
)
