package com.fixbox.task

import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** Schedule / unschedule / start / stop / complete and completed immutability (docs/api.md §8, domain.md §9 §10, D-44). */
class TaskWorkflowApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var tasks: TaskRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var car: ProjectEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        val owner = user("demo")
        val friend = user("friend")
        user("stranger")
        car = car(owner)
        members.save(
            ProjectMemberEntity(projectId = car.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = Instant.now()),
        )
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `any member schedules, reschedules and unschedules a ready task`() {
        val taskId = createTask(loggedIn("demo"))
        val browser = loggedIn("friend")
        val before = backdate(taskId)

        browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 90)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("SCHEDULED") }
            jsonPath("$.scheduledStartAt") { value("2026-10-04T08:00:00Z") }
            jsonPath("$.scheduledDurationMinutes") { value(90) }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "UNSCHEDULE", "JOIN")) }
        }
        assertNotEquals(before, tasks.findById(taskId).get().updatedAt)

        browser.post(scheduleOf(taskId), schedule("2026-10-05T16:30:00Z", 15)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("SCHEDULED") }
            jsonPath("$.scheduledStartAt") { value("2026-10-05T16:30:00Z") }
            jsonPath("$.scheduledDurationMinutes") { value(15) }
        }

        browser.delete(scheduleOf(taskId)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.scheduledStartAt") { value(null) }
            jsonPath("$.scheduledDurationMinutes") { value(null) }
        }
    }

    @Test
    fun `past dates are allowed and the duration is 15 to 1440 minutes`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)

        for (duration in listOf(14, 1441, 0, -1)) {
            browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", duration))
                .andExpectError(400, "VALIDATION_ERROR")
                .andExpect { jsonPath("$.details.durationMinutes") { exists() } }
        }
        browser.post(scheduleOf(taskId), """{ "durationMinutes": 60 }""").andExpectError(400, "MALFORMED_REQUEST")
        browser.post(scheduleOf(taskId), """{ "startAt": "tomorrow", "durationMinutes": 60 }""")
            .andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(TaskStatus.READY, tasks.findById(taskId).get().status)

        browser.post(scheduleOf(taskId), schedule("2020-01-01T10:00:00Z", 1440)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("SCHEDULED") }
            jsonPath("$.scheduledStartAt") { value("2020-01-01T10:00:00Z") }
        }
    }

    @Test
    fun `scheduling a task with a missing item is TASK_NOT_READY`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        browser.post(itemsOf(taskId), """{ "type": "PART", "name": "Water pump" }""")
            .andExpect { jsonPath("$.status") { value("TODO") } }

        browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60)).andExpectError(422, "TASK_NOT_READY")
        assertNull(tasks.findById(taskId).get().scheduledStartAt)
    }

    @Test
    fun `a participant starts a scheduled task, stops it and completes it`() {
        val browser = loggedIn("friend")
        val taskId = createTask(browser)
        browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60)).andExpect { status { isOk() } }

        browser.post(actionOf(taskId, "start")).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("IN_PROGRESS") }
            jsonPath("$.scheduledStartAt") { value("2026-10-04T08:00:00Z") }
            jsonPath("$.scheduledDurationMinutes") { value(60) }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "STOP", "COMPLETE", "LEAVE")) }
        }

        browser.post(actionOf(taskId, "stop")).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.scheduledStartAt") { value(null) }
            jsonPath("$.scheduledDurationMinutes") { value(null) }
        }

        browser.post(actionOf(taskId, "start")).andExpect {
            jsonPath("$.status") { value("IN_PROGRESS") }
            jsonPath("$.scheduledStartAt") { value(null) }
        }
        val before = backdate(taskId)
        browser.post(actionOf(taskId, "complete")).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("COMPLETED") }
            jsonPath("$.scheduledStartAt") { value(null) }
            jsonPath("$.allowedActions") { isEmpty() }
        }
        assertNotEquals(before, tasks.findById(taskId).get().updatedAt)
    }

    @Test
    fun `stopping a task whose items are missing goes back to TODO`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        browser.post(actionOf(taskId, "start")).andExpect { status { isOk() } }
        browser.post(itemsOf(taskId), """{ "type": "TOOL", "name": "Torque wrench" }""")
            .andExpect { jsonPath("$.status") { value("IN_PROGRESS") } }

        browser.post(actionOf(taskId, "stop")).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("TODO") }
        }
    }

    @Test
    fun `only participants start, stop and complete`() {
        val taskId = createTask(loggedIn("demo"))
        val friend = loggedIn("friend")

        friend.post(actionOf(taskId, "start")).andExpectError(403, "TASK_PARTICIPANT_REQUIRED")
        setStatus(taskId, TaskStatus.IN_PROGRESS)
        friend.post(actionOf(taskId, "stop")).andExpectError(403, "TASK_PARTICIPANT_REQUIRED")
        friend.post(actionOf(taskId, "complete")).andExpectError(403, "TASK_PARTICIPANT_REQUIRED")
        assertEquals(TaskStatus.IN_PROGRESS, tasks.findById(taskId).get().status)

        friend.post("/api/v1/tasks/$taskId/participants/me").andExpect { status { isOk() } }
        friend.post(actionOf(taskId, "complete")).andExpect { jsonPath("$.status") { value("COMPLETED") } }
    }

    @Test
    fun `invalid transitions are TASK_INVALID_TRANSITION and change nothing`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)

        browser.delete(scheduleOf(taskId)).andExpectError(422, "TASK_INVALID_TRANSITION")
        browser.post(actionOf(taskId, "stop")).andExpectError(422, "TASK_INVALID_TRANSITION")
        browser.post(actionOf(taskId, "complete")).andExpectError(422, "TASK_INVALID_TRANSITION")

        browser.post(itemsOf(taskId), """{ "type": "PART", "name": "Water pump" }""")
            .andExpect { jsonPath("$.status") { value("TODO") } }
        browser.post(actionOf(taskId, "start")).andExpectError(422, "TASK_INVALID_TRANSITION")

        setStatus(taskId, TaskStatus.IN_PROGRESS)
        browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60))
            .andExpectError(422, "TASK_INVALID_TRANSITION")
        browser.delete(scheduleOf(taskId)).andExpectError(422, "TASK_INVALID_TRANSITION")
        browser.post(actionOf(taskId, "start")).andExpectError(422, "TASK_INVALID_TRANSITION")

        val task = tasks.findById(taskId).get()
        assertEquals(TaskStatus.IN_PROGRESS, task.status)
        assertNull(task.scheduledStartAt)
    }

    @Test
    fun `a completed task is immutable, for participants and others alike`() {
        val owner = loggedIn("demo")
        val taskId = createTask(owner)
        owner.post(actionOf(taskId, "start")).andExpect { status { isOk() } }
        owner.post(actionOf(taskId, "complete")).andExpect {
            jsonPath("$.allowedActions") { value(mutableListOf("DELETE")) }
        }

        for (browser in listOf(owner, loggedIn("friend"))) {
            browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60)).andExpectError(422, "TASK_COMPLETED")
            browser.delete(scheduleOf(taskId)).andExpectError(422, "TASK_COMPLETED")
            for (action in listOf("start", "stop", "complete")) {
                browser.post(actionOf(taskId, action)).andExpectError(422, "TASK_COMPLETED")
            }
            browser.put("/api/v1/tasks/$taskId", """{ "category": "ENGINE", "title": "Again" }""")
                .andExpectError(422, "TASK_COMPLETED")
            browser.post(itemsOf(taskId), """{ "type": "PART", "name": "Belt" }""").andExpectError(422, "TASK_COMPLETED")
        }
        assertEquals(TaskStatus.COMPLETED, tasks.findById(taskId).get().status)

        owner.delete("/api/v1/tasks/$taskId").andExpect { status { isNoContent() } }
    }

    @Test
    fun `non-members and missing tasks get TASK_NOT_FOUND`() {
        val taskId = createTask(loggedIn("demo"))
        val stranger = loggedIn("stranger")
        val owner = loggedIn("demo")

        stranger.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60)).andExpectError(404, "TASK_NOT_FOUND")
        stranger.delete(scheduleOf(taskId)).andExpectError(404, "TASK_NOT_FOUND")
        for (action in listOf("start", "stop", "complete")) {
            stranger.post(actionOf(taskId, action)).andExpectError(404, "TASK_NOT_FOUND")
            owner.post(actionOf(UUID.randomUUID(), action)).andExpectError(404, "TASK_NOT_FOUND")
        }
        assertEquals(TaskStatus.READY, tasks.findById(taskId).get().status)
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        val taskId = UUID.randomUUID()
        browser.post(scheduleOf(taskId), schedule("2026-10-04T08:00:00Z", 60)).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.delete(scheduleOf(taskId)).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.post(actionOf(taskId, "start")).andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    private fun backdate(taskId: UUID): Instant {
        val before = Instant.parse("2026-01-01T00:00:00Z")
        tasks.save(tasks.findById(taskId).get().apply { updatedAt = before })
        return before
    }

    private fun setStatus(taskId: UUID, status: TaskStatus) {
        tasks.save(tasks.findById(taskId).get().apply { this.status = status })
    }

    private fun car(owner: UserEntity): ProjectEntity {
        val now = Instant.now()
        val project = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Honda", model = "Civic", year = 1996, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        members.save(
            ProjectMemberEntity(projectId = project.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now),
        )
        return project
    }

    private fun user(username: String): UserEntity {
        val now = Instant.now()
        return users.save(
            UserEntity(
                username = username,
                email = "$username@fixbox.local",
                passwordHash = passwordEncoder.encode(PASSWORD)!!,
                emailVerified = true,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun loggedIn(username: String) = Browser(mockMvc).apply {
        fetchCsrfToken()
        login("$username@fixbox.local", PASSWORD).andExpect { status { isOk() } }
        fetchCsrfToken()
    }

    private fun createTask(browser: Browser): UUID =
        idOf(
            browser.post("/api/v1/projects/${car.id}/tasks", """{ "category": "ENGINE", "title": "Timing belt" }""")
                .andExpect { status { isCreated() } }
                .andReturn().response.contentAsString,
        )

    private fun idOf(json: String): UUID = UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1])

    companion object {
        private const val PASSWORD = "Password123"

        private fun schedule(startAt: String, durationMinutes: Int) =
            """{ "startAt": "$startAt", "durationMinutes": $durationMinutes }"""

        private fun scheduleOf(taskId: UUID) = "/api/v1/tasks/$taskId/schedule"

        private fun itemsOf(taskId: UUID) = "/api/v1/tasks/$taskId/items"

        private fun actionOf(taskId: UUID, action: String) = "/api/v1/tasks/$taskId/$action"
    }
}
