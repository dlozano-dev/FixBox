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

/** Readiness, item recalculation, workflow transitions and `allowedActions` (domain.md §9 §10 §11 §13, D-44). */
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

    @Test
    fun `schedule moves READY to SCHEDULED and reschedules a SCHEDULED task`() {
        val later = START_AT.plusSeconds(3600)
        val scheduled = task(TaskStatus.READY).apply { TaskWorkflow.schedule(this, START_AT, 90) }
        assertEquals(TaskStatus.SCHEDULED, scheduled.status)
        assertEquals(START_AT, scheduled.scheduledStartAt)
        assertEquals(90, scheduled.scheduledDurationMinutes)

        TaskWorkflow.schedule(scheduled, later, 30)
        assertEquals(TaskStatus.SCHEDULED, scheduled.status)
        assertEquals(later, scheduled.scheduledStartAt)
        assertEquals(30, scheduled.scheduledDurationMinutes)
    }

    @Test
    fun `schedule rejects TODO as not ready, IN_PROGRESS as invalid and COMPLETED`() {
        assertRejected(ErrorCode.TASK_NOT_READY, TaskStatus.TODO) { TaskWorkflow.schedule(it, START_AT, 60) }
        assertRejected(ErrorCode.TASK_INVALID_TRANSITION, TaskStatus.IN_PROGRESS, scheduled = true) {
            TaskWorkflow.schedule(it, START_AT.plusSeconds(60), 30)
        }
        assertRejected(ErrorCode.TASK_COMPLETED, TaskStatus.COMPLETED) { TaskWorkflow.schedule(it, START_AT, 60) }
    }

    @Test
    fun `unschedule moves SCHEDULED to READY and deletes the schedule`() {
        val task = task(TaskStatus.SCHEDULED, scheduled = true).apply { TaskWorkflow.unschedule(this) }
        assertEquals(TaskStatus.READY, task.status)
        assertUnscheduled(task)

        for (from in listOf(TaskStatus.TODO, TaskStatus.READY, TaskStatus.IN_PROGRESS)) {
            assertRejected(ErrorCode.TASK_INVALID_TRANSITION, from) { TaskWorkflow.unschedule(it) }
        }
        assertRejected(ErrorCode.TASK_COMPLETED, TaskStatus.COMPLETED) { TaskWorkflow.unschedule(it) }
    }

    @Test
    fun `start moves READY and SCHEDULED to IN_PROGRESS and keeps the schedule`() {
        val fromReady = task(TaskStatus.READY).apply { TaskWorkflow.start(this) }
        assertEquals(TaskStatus.IN_PROGRESS, fromReady.status)
        assertUnscheduled(fromReady)

        val fromScheduled = task(TaskStatus.SCHEDULED, scheduled = true).apply { TaskWorkflow.start(this) }
        assertEquals(TaskStatus.IN_PROGRESS, fromScheduled.status)
        assertEquals(START_AT, fromScheduled.scheduledStartAt)
        assertEquals(60, fromScheduled.scheduledDurationMinutes)

        for (from in listOf(TaskStatus.TODO, TaskStatus.IN_PROGRESS)) {
            assertRejected(ErrorCode.TASK_INVALID_TRANSITION, from) { TaskWorkflow.start(it) }
        }
        assertRejected(ErrorCode.TASK_COMPLETED, TaskStatus.COMPLETED) { TaskWorkflow.start(it) }
    }

    @Test
    fun `stop recalculates TODO or READY and deletes the schedule`() {
        val ready = task(TaskStatus.IN_PROGRESS, scheduled = true).apply { TaskWorkflow.stop(this, listOf(true)) }
        assertEquals(TaskStatus.READY, ready.status)
        assertUnscheduled(ready)

        val todo = task(TaskStatus.IN_PROGRESS, scheduled = true).apply { TaskWorkflow.stop(this, listOf(true, false)) }
        assertEquals(TaskStatus.TODO, todo.status)
        assertUnscheduled(todo)

        assertEquals(TaskStatus.READY, task(TaskStatus.IN_PROGRESS).apply { TaskWorkflow.stop(this, emptyList()) }.status)

        for (from in listOf(TaskStatus.TODO, TaskStatus.READY, TaskStatus.SCHEDULED)) {
            assertRejected(ErrorCode.TASK_INVALID_TRANSITION, from) { TaskWorkflow.stop(it, emptyList()) }
        }
        assertRejected(ErrorCode.TASK_COMPLETED, TaskStatus.COMPLETED) { TaskWorkflow.stop(it, emptyList()) }
    }

    @Test
    fun `complete moves IN_PROGRESS to COMPLETED and clears the schedule`() {
        val task = task(TaskStatus.IN_PROGRESS, scheduled = true).apply { TaskWorkflow.complete(this) }
        assertEquals(TaskStatus.COMPLETED, task.status)
        assertUnscheduled(task)

        for (from in listOf(TaskStatus.TODO, TaskStatus.READY, TaskStatus.SCHEDULED)) {
            assertRejected(ErrorCode.TASK_INVALID_TRANSITION, from) { TaskWorkflow.complete(it) }
        }
        assertRejected(ErrorCode.TASK_COMPLETED, TaskStatus.COMPLETED) { TaskWorkflow.complete(it) }
    }

    /** The task is left exactly as it was when a transition is rejected. */
    private fun assertRejected(code: ErrorCode, from: TaskStatus, scheduled: Boolean = false, transition: (TaskEntity) -> Unit) {
        val task = task(from, scheduled)
        val error = assertFailsWith<ApiException> { transition(task) }
        assertEquals(code, error.code, "from $from")
        assertEquals(from, task.status)
        assertEquals(if (scheduled) START_AT else null, task.scheduledStartAt)
    }

    private fun assertUnscheduled(task: TaskEntity) {
        assertNull(task.scheduledStartAt)
        assertNull(task.scheduledDurationMinutes)
    }

    private fun recalculated(status: TaskStatus, availability: List<Boolean>, scheduled: Boolean = false): TaskEntity =
        task(status, scheduled).apply { TaskWorkflow.recalculate(this, availability) }

    private fun task(status: TaskStatus, scheduled: Boolean = false) = TaskEntity(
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

    private companion object {
        val START_AT: Instant = Instant.parse("2026-10-04T08:00:00Z")
    }
}
