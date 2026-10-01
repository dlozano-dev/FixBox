package com.fixbox.task

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.project.ProjectRole
import com.fixbox.task.TaskAction.COMPLETE
import com.fixbox.task.TaskAction.DELETE
import com.fixbox.task.TaskAction.EDIT
import com.fixbox.task.TaskAction.JOIN
import com.fixbox.task.TaskAction.LEAVE
import com.fixbox.task.TaskAction.SCHEDULE
import com.fixbox.task.TaskAction.START
import com.fixbox.task.TaskAction.STOP
import com.fixbox.task.TaskAction.UNSCHEDULE
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Readiness, item recalculation and `allowedActions` (domain.md §9 §11 §13). */
class TaskWorkflowTest {

    @Test
    fun `a task is ready when every item is available, and with no items`() {
        assertTrue(TaskWorkflow.isReady(emptyList()))
        assertTrue(TaskWorkflow.isReady(listOf(true, true)))
        assertFalse(TaskWorkflow.isReady(listOf(true, false)))
        assertEquals(TaskStatus.READY, TaskWorkflow.initialStatus())
    }

    @Test
    fun `owner, always a participant`() {
        fun actions(status: TaskStatus) = TaskWorkflow.allowedActions(status, ProjectRole.OWNER, isParticipant = true)

        assertEquals(listOf(EDIT, DELETE), actions(TaskStatus.TODO))
        assertEquals(listOf(EDIT, DELETE, SCHEDULE, START), actions(TaskStatus.READY))
        assertEquals(listOf(EDIT, DELETE, SCHEDULE, UNSCHEDULE, START), actions(TaskStatus.SCHEDULED))
        assertEquals(listOf(EDIT, DELETE, STOP, COMPLETE), actions(TaskStatus.IN_PROGRESS))
        assertEquals(listOf(DELETE), actions(TaskStatus.COMPLETED))
    }

    @Test
    fun `member who participates can leave and run the task, but not delete it`() {
        fun actions(status: TaskStatus) = TaskWorkflow.allowedActions(status, ProjectRole.MEMBER, isParticipant = true)

        assertEquals(listOf(EDIT, LEAVE), actions(TaskStatus.TODO))
        assertEquals(listOf(EDIT, SCHEDULE, START, LEAVE), actions(TaskStatus.READY))
        assertEquals(listOf(EDIT, SCHEDULE, UNSCHEDULE, START, LEAVE), actions(TaskStatus.SCHEDULED))
        assertEquals(listOf(EDIT, STOP, COMPLETE, LEAVE), actions(TaskStatus.IN_PROGRESS))
        assertEquals(emptyList(), actions(TaskStatus.COMPLETED))
    }

    @Test
    fun `member who does not participate can join and schedule, but not start, stop or complete`() {
        fun actions(status: TaskStatus) = TaskWorkflow.allowedActions(status, ProjectRole.MEMBER, isParticipant = false)

        assertEquals(listOf(EDIT, JOIN), actions(TaskStatus.TODO))
        assertEquals(listOf(EDIT, SCHEDULE, JOIN), actions(TaskStatus.READY))
        assertEquals(listOf(EDIT, SCHEDULE, UNSCHEDULE, JOIN), actions(TaskStatus.SCHEDULED))
        assertEquals(listOf(EDIT, JOIN), actions(TaskStatus.IN_PROGRESS))
        assertEquals(emptyList(), actions(TaskStatus.COMPLETED))
    }

    @Test
    fun `TODO and READY follow readiness`() {
        for (from in listOf(TaskStatus.TODO, TaskStatus.READY)) {
            assertEquals(TaskStatus.READY, recalculated(from, listOf(true, true)).status)
            assertEquals(TaskStatus.READY, recalculated(from, emptyList()).status)
            assertEquals(TaskStatus.TODO, recalculated(from, listOf(true, false)).status)
        }
    }

    @Test
    fun `SCHEDULED drops to TODO and loses its schedule when an item is missing`() {
        val dropped = recalculated(TaskStatus.SCHEDULED, listOf(true, false), scheduled = true)
        assertEquals(TaskStatus.TODO, dropped.status)
        assertNull(dropped.scheduledStartAt)
        assertNull(dropped.scheduledDurationMinutes)

        val kept = recalculated(TaskStatus.SCHEDULED, listOf(true), scheduled = true)
        assertEquals(TaskStatus.SCHEDULED, kept.status)
        assertEquals(START_AT, kept.scheduledStartAt)
        assertEquals(60, kept.scheduledDurationMinutes)
    }

    @Test
    fun `IN_PROGRESS keeps its status and schedule whatever the items`() {
        for (availability in listOf(listOf(false), listOf(true), emptyList())) {
            val task = recalculated(TaskStatus.IN_PROGRESS, availability, scheduled = true)
            assertEquals(TaskStatus.IN_PROGRESS, task.status)
            assertEquals(START_AT, task.scheduledStartAt)
        }
        assertEquals(TaskStatus.IN_PROGRESS, recalculated(TaskStatus.IN_PROGRESS, listOf(false)).status)
    }

    @Test
    fun `COMPLETED rejects item changes`() {
        val error = assertFailsWith<ApiException> { recalculated(TaskStatus.COMPLETED, listOf(false)) }
        assertEquals(ErrorCode.TASK_COMPLETED, error.code)
    }

    private fun recalculated(status: TaskStatus, availability: List<Boolean>, scheduled: Boolean = false): TaskEntity {
        val task = TaskEntity(
            projectId = UUID.randomUUID(),
            category = TaskCategory.ENGINE,
            title = "Task",
            status = status,
            sortOrder = 0,
            scheduledStartAt = if (scheduled) START_AT else null,
            scheduledDurationMinutes = if (scheduled) 60 else null,
            createdBy = UUID.randomUUID(),
            createdAt = START_AT,
            updatedAt = START_AT,
        )
        TaskWorkflow.recalculate(task, availability)
        return task
    }

    private companion object {
        val START_AT: Instant = Instant.parse("2026-10-04T08:00:00Z")
    }
}
