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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Task item endpoints and status recalculation (docs/api.md §8 Items, domain.md §8 §9 §13, D-40). */
class TaskItemApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var tasks: TaskRepository

    @Autowired
    private lateinit var items: TaskItemRepository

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
        val now = Instant.now()
        car = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Honda", model = "Civic", year = 1996, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        members.save(ProjectMemberEntity(projectId = car.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now))
        members.save(ProjectMemberEntity(projectId = car.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = now))
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `member adds items, normalized and appended to their type, and the task follows readiness`() {
        val browser = loggedIn("friend")
        val taskId = createTask(browser)

        browser.post(
            itemsOf(taskId),
            """{ "type": "PART", "name": "  Timing belt ", "quantity": 1, "unitPrice": 45.90,
                 "url": " https://example.com/belt ", "notes": " ", "available": true }""",
        ).andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.items[0].name") { value("Timing belt") }
            jsonPath("$.items[0].url") { value("https://example.com/belt") }
            jsonPath("$.items[0].notes") { value(null) }
            jsonPath("$.items[0].available") { value(true) }
            jsonPath("$.items[0].sortOrder") { value(0) }
        }
        browser.post(itemsOf(taskId), """{ "type": "TOOL", "name": "Torque wrench" }""").andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("TODO") }
            jsonPath("$.items[1].type") { value("TOOL") }
            jsonPath("$.items[1].quantity") { value(1) }
            jsonPath("$.items[1].unitPrice") { value(null) }
            jsonPath("$.items[1].available") { value(false) }
            jsonPath("$.items[1].sortOrder") { value(0) }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "LEAVE")) }
        }
        browser.post(itemsOf(taskId), """{ "type": "PART", "name": "Tensioner", "quantity": 2, "unitPrice": 20 }""")
            .andExpect {
                jsonPath("$.items[*].name") { value(mutableListOf("Timing belt", "Tensioner", "Torque wrench")) }
                jsonPath("$.items[1].sortOrder") { value(1) }
                jsonPath("$.itemCount") { value(3) }
                jsonPath("$.availableItemCount") { value(1) }
                jsonPath("$.estimatedPartsCost") { value(85.9) }
            }
        assertEquals(TaskStatus.TODO, tasks.findById(taskId).get().status)
    }

    @Test
    fun `ticking and unticking availability recalculates the status`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        val itemId = addItem(browser, taskId, """{ "type": "PART", "name": "Belt" }""")
        assertEquals(TaskStatus.TODO, tasks.findById(taskId).get().status)

        browser.put(availableOf(itemId), """{ "available": true }""").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.items[0].available") { value(true) }
            jsonPath("$.availableItemCount") { value(1) }
        }
        browser.put(availableOf(itemId), """{ "available": false }""").andExpect {
            jsonPath("$.status") { value("TODO") }
        }
        browser.put(availableOf(itemId), "{}").andExpectError(400, "MALFORMED_REQUEST")
    }

    @Test
    fun `full update replaces every field, and changing type appends the item`() {
        val browser = loggedIn("friend")
        val taskId = createTask(browser)
        addItem(browser, taskId, """{ "type": "TOOL", "name": "Jack", "available": true }""")
        val itemId = addItem(
            browser, taskId,
            """{ "type": "PART", "name": "Belt", "quantity": 2, "unitPrice": 10, "url": "http://x.es", "notes": "OEM",
                 "available": true }""",
        )

        browser.put(itemOf(itemId), """{ "type": "TOOL", "name": "Belt tool" }""").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("TODO") }
            jsonPath("$.items[*].name") { value(mutableListOf("Jack", "Belt tool")) }
            jsonPath("$.items[1].type") { value("TOOL") }
            jsonPath("$.items[1].sortOrder") { value(1) }
            jsonPath("$.items[1].quantity") { value(1) }
            jsonPath("$.items[1].unitPrice") { value(null) }
            jsonPath("$.items[1].url") { value(null) }
            jsonPath("$.items[1].notes") { value(null) }
            jsonPath("$.items[1].available") { value(false) }
        }
    }

    @Test
    fun `deleting the last missing item makes the task ready`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        addItem(browser, taskId, """{ "type": "PART", "name": "Belt", "available": true }""")
        val missing = addItem(browser, taskId, """{ "type": "TOOL", "name": "Puller" }""")

        browser.delete(itemOf(missing)).andExpect {
            status { isOk() }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.items[*].name") { value(mutableListOf("Belt")) }
        }
        assertEquals(1, items.count())
    }

    @Test
    fun `a scheduled task loses its schedule when an item becomes unavailable or a missing item is added`() {
        val browser = loggedIn("friend")
        val taskId = createTask(browser)
        val itemId = addItem(browser, taskId, """{ "type": "PART", "name": "Belt", "available": true }""")

        schedule(taskId)
        browser.put(availableOf(itemId), """{ "available": true }""").andExpect {
            jsonPath("$.status") { value("SCHEDULED") }
            jsonPath("$.scheduledStartAt") { value("2026-10-04T08:00:00Z") }
        }
        browser.put(availableOf(itemId), """{ "available": false }""").andExpect {
            jsonPath("$.status") { value("TODO") }
            jsonPath("$.scheduledStartAt") { value(null) }
            jsonPath("$.scheduledDurationMinutes") { value(null) }
        }

        browser.put(availableOf(itemId), """{ "available": true }""")
        schedule(taskId)
        browser.post(itemsOf(taskId), """{ "type": "TOOL", "name": "Puller" }""").andExpect {
            jsonPath("$.status") { value("TODO") }
            jsonPath("$.scheduledStartAt") { value(null) }
        }
    }

    @Test
    fun `an in-progress task keeps its status while items change`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        setStatus(taskId, TaskStatus.IN_PROGRESS)

        val itemId = addItem(browser, taskId, """{ "type": "PART", "name": "Belt" }""")
        browser.put(availableOf(itemId), """{ "available": true }""").andExpect { jsonPath("$.status") { value("IN_PROGRESS") } }
        browser.delete(itemOf(itemId)).andExpect { jsonPath("$.status") { value("IN_PROGRESS") } }
    }

    @Test
    fun `items of a completed task cannot change`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        val itemId = addItem(browser, taskId, """{ "type": "PART", "name": "Belt" }""")
        setStatus(taskId, TaskStatus.COMPLETED)

        browser.post(itemsOf(taskId), """{ "type": "PART", "name": "X" }""").andExpectError(422, "TASK_COMPLETED")
        browser.put(itemOf(itemId), """{ "type": "PART", "name": "X" }""").andExpectError(422, "TASK_COMPLETED")
        browser.put(availableOf(itemId), """{ "available": true }""").andExpectError(422, "TASK_COMPLETED")
        browser.delete(itemOf(itemId)).andExpectError(422, "TASK_COMPLETED")

        val item = items.findById(itemId).get()
        assertEquals("Belt", item.name)
        assertEquals(false, item.available)
        assertEquals(TaskStatus.COMPLETED, tasks.findById(taskId).get().status)
    }

    @Test
    fun `item changes bump the task's updatedAt`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)
        setStatus(taskId, TaskStatus.READY, Instant.parse("2026-01-01T00:00:00Z"))

        addItem(browser, taskId, """{ "type": "PART", "name": "Belt" }""")
        assertTrue(tasks.findById(taskId).get().updatedAt.isAfter(Instant.parse("2026-01-01T00:00:00Z")))
    }

    @Test
    fun `non-members and missing ids get the resource's own 404`() {
        val taskId = createTask(loggedIn("demo"))
        val itemId = addItem(loggedIn("demo"), taskId, """{ "type": "PART", "name": "Belt" }""")
        val browser = loggedIn("stranger")

        browser.post(itemsOf(taskId), """{ "type": "PART", "name": "X" }""").andExpectError(404, "TASK_NOT_FOUND")
        browser.put(itemOf(itemId), """{ "type": "PART", "name": "X" }""").andExpectError(404, "TASK_ITEM_NOT_FOUND")
        browser.put(availableOf(itemId), """{ "available": true }""").andExpectError(404, "TASK_ITEM_NOT_FOUND")
        browser.delete(itemOf(itemId)).andExpectError(404, "TASK_ITEM_NOT_FOUND")
        loggedIn("demo").delete(itemOf(UUID.randomUUID())).andExpectError(404, "TASK_ITEM_NOT_FOUND")
        loggedIn("demo").post(itemsOf(UUID.randomUUID()), """{ "type": "PART", "name": "X" }""")
            .andExpectError(404, "TASK_NOT_FOUND")
        assertEquals("Belt", items.findById(itemId).get().name)
    }

    @Test
    fun `invalid item input`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser)

        browser.post(
            itemsOf(taskId),
            """{ "type": "PART", "name": " ", "quantity": 0, "unitPrice": -1, "url": "ftp://example.com",
                 "notes": "${"x".repeat(DESCRIPTION_MAX_LENGTH + 1)}" }""",
        ).andExpectError(400, "VALIDATION_ERROR").andExpect {
            jsonPath("$.details.name") { exists() }
            jsonPath("$.details.quantity") { exists() }
            jsonPath("$.details.unitPrice") { exists() }
            jsonPath("$.details.url") { exists() }
            jsonPath("$.details.notes") { exists() }
        }
        for (body in listOf(
            """{ "type": "PART", "name": "${"x".repeat(201)}" }""",
            """{ "type": "PART", "name": "X", "quantity": 1.555 }""",
            """{ "type": "PART", "name": "X", "unitPrice": 1.555 }""",
            """{ "type": "PART", "name": "X", "url": "javascript:alert(1)" }""",
            """{ "type": "PART", "name": "X", "url": "https://" }""",
        )) {
            browser.post(itemsOf(taskId), body).andExpectError(400, "VALIDATION_ERROR")
        }
        browser.post(itemsOf(taskId), """{ "name": "No type" }""").andExpectError(400, "MALFORMED_REQUEST")
        browser.post(itemsOf(taskId), """{ "type": "CONSUMABLE", "name": "X" }""").andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(0, items.count())
        assertNull(tasks.findById(taskId).get().scheduledStartAt)
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        browser.post(itemsOf(UUID.randomUUID()), """{ "type": "PART", "name": "X" }""")
            .andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.delete(itemOf(UUID.randomUUID())).andExpectError(401, "AUTHENTICATION_REQUIRED")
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

    /** Returns the id of the created item (the response is the task, so look for the new row). */
    private fun addItem(browser: Browser, taskId: UUID, json: String): UUID {
        val before = items.findAll().map { it.id }.toSet()
        browser.post(itemsOf(taskId), json).andExpect { status { isCreated() } }
        return items.findAll().map { it.id }.single { it !in before }
    }

    /** Scheduling gets its endpoint in FIX-040; set it directly. */
    private fun schedule(taskId: UUID) {
        val task = tasks.findById(taskId).get()
        task.status = TaskStatus.SCHEDULED
        task.scheduledStartAt = Instant.parse("2026-10-04T08:00:00Z")
        task.scheduledDurationMinutes = 60
        tasks.save(task)
    }

    private fun setStatus(taskId: UUID, status: TaskStatus, updatedAt: Instant = Instant.now()) {
        val task = tasks.findById(taskId).get()
        task.status = status
        task.updatedAt = updatedAt
        tasks.save(task)
    }

    private fun idOf(json: String): UUID = UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1])

    companion object {
        private const val PASSWORD = "Password123"

        private fun itemsOf(taskId: UUID) = "/api/v1/tasks/$taskId/items"

        private fun itemOf(itemId: UUID) = "/api/v1/task-items/$itemId"

        private fun availableOf(itemId: UUID) = "/api/v1/task-items/$itemId/available"
    }
}
