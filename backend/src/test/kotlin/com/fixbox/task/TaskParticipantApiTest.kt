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

/** Join / leave a task and the member cleanup hook (docs/api.md §8, domain.md §6 §11, D-41). */
class TaskParticipantApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var tasks: TaskRepository

    @Autowired
    private lateinit var participants: TaskParticipantRepository

    @Autowired
    private lateinit var participantService: TaskParticipantService

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var car: ProjectEntity
    private lateinit var friend: UserEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        val owner = user("demo")
        friend = user("friend")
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
    fun `member joins and leaves a task, both idempotent`() {
        val taskId = createTask(loggedIn("demo"))
        val browser = loggedIn("friend")

        browser.get(taskOf(taskId)).andExpect {
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "JOIN")) }
        }
        repeat(2) {
            browser.post(participantsOf(taskId)).andExpect {
                status { isOk() }
                jsonPath("$.participants[*].username") { value(mutableListOf("demo", "friend")) }
                jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "START", "LEAVE")) }
            }
        }
        assertEquals(2, participantCount(taskId))

        repeat(2) {
            browser.delete(participantsOf(taskId)).andExpect {
                status { isOk() }
                jsonPath("$.participants[*].username") { value(mutableListOf("demo")) }
                jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "JOIN")) }
            }
        }
        assertEquals(1, participantCount(taskId))
    }

    @Test
    fun `joining and leaving do not bump the task's updatedAt`() {
        val taskId = createTask(loggedIn("demo"))
        val before = Instant.parse("2026-01-01T00:00:00Z")
        tasks.save(tasks.findById(taskId).get().apply { updatedAt = before })

        val browser = loggedIn("friend")
        browser.post(participantsOf(taskId)).andExpect { status { isOk() } }
        browser.delete(participantsOf(taskId)).andExpect { status { isOk() } }
        assertEquals(before, tasks.findById(taskId).get().updatedAt)
    }

    @Test
    fun `a member creator can leave their own task`() {
        val browser = loggedIn("friend")
        val taskId = createTask(browser)

        browser.delete(participantsOf(taskId)).andExpect {
            status { isOk() }
            jsonPath("$.participants[*].username") { value(mutableListOf("demo")) }
        }
    }

    @Test
    fun `the owner cannot leave, and joining again is a no-op`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)

        browser.delete(participantsOf(taskId)).andExpectError(422, "OWNER_CANNOT_LEAVE")
        browser.post(participantsOf(taskId)).andExpect {
            status { isOk() }
            jsonPath("$.participants[*].username") { value(mutableListOf("demo")) }
        }
        assertEquals(1, participantCount(taskId))
    }

    @Test
    fun `participants of a completed task cannot change`() {
        val taskId = createTask(loggedIn("friend"))
        tasks.save(tasks.findById(taskId).get().apply { status = TaskStatus.COMPLETED })
        val other = createTask(loggedIn("demo"))
        tasks.save(tasks.findById(other).get().apply { status = TaskStatus.COMPLETED })

        loggedIn("friend").delete(participantsOf(taskId)).andExpectError(422, "TASK_COMPLETED")
        loggedIn("demo").delete(participantsOf(taskId)).andExpectError(422, "TASK_COMPLETED")
        loggedIn("friend").post(participantsOf(other)).andExpectError(422, "TASK_COMPLETED")

        assertEquals(2, participantCount(taskId))
        assertEquals(1, participantCount(other))
    }

    @Test
    fun `an in-progress task can be left`() {
        val taskId = createTask(loggedIn("friend"))
        tasks.save(tasks.findById(taskId).get().apply { status = TaskStatus.IN_PROGRESS })

        loggedIn("friend").delete(participantsOf(taskId)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("IN_PROGRESS") }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "JOIN")) }
        }
    }

    @Test
    fun `non-members and missing tasks get TASK_NOT_FOUND`() {
        val taskId = createTask(loggedIn("demo"))
        val browser = loggedIn("stranger")

        browser.post(participantsOf(taskId)).andExpectError(404, "TASK_NOT_FOUND")
        browser.delete(participantsOf(taskId)).andExpectError(404, "TASK_NOT_FOUND")
        loggedIn("demo").post(participantsOf(UUID.randomUUID())).andExpectError(404, "TASK_NOT_FOUND")
        assertEquals(1, participantCount(taskId))
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        browser.post(participantsOf(UUID.randomUUID())).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.delete(participantsOf(UUID.randomUUID())).andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    @Test
    fun `removeFromProject deletes the user's participations in that car only, completed tasks included`() {
        val friendBrowser = loggedIn("friend")
        val open = createTask(friendBrowser)
        val completed = createTask(friendBrowser)
        tasks.save(tasks.findById(completed).get().apply { status = TaskStatus.COMPLETED })
        val elsewhere = createTask(friendBrowser, car(friend))

        participantService.removeFromProject(car.id, friend.id)

        assertEquals(listOf(car.ownerId), participantIds(open))
        assertEquals(listOf(car.ownerId), participantIds(completed))
        assertEquals(listOf(friend.id), participantIds(elsewhere))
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

    private fun createTask(browser: Browser, project: ProjectEntity = car): UUID =
        idOf(
            browser.post("/api/v1/projects/${project.id}/tasks", """{ "category": "ENGINE", "title": "Timing belt" }""")
                .andExpect { status { isCreated() } }
                .andReturn().response.contentAsString,
        )

    private fun participantIds(taskId: UUID): List<UUID> =
        participants.findAll().filter { it.taskId == taskId }.map { it.userId }

    private fun participantCount(taskId: UUID): Int = participantIds(taskId).size

    private fun idOf(json: String): UUID = UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1])

    companion object {
        private const val PASSWORD = "Password123"

        private fun taskOf(taskId: UUID) = "/api/v1/tasks/$taskId"

        private fun participantsOf(taskId: UUID) = "/api/v1/tasks/$taskId/participants/me"
    }
}
