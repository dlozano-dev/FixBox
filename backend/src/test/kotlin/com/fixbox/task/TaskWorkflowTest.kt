package com.fixbox.task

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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Readiness and `allowedActions` (domain.md §9 §11 §13). */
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
}
