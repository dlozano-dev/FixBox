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
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Task CRUD, list, reorder and permissions (docs/api.md §8, domain.md §7 §11 §13). */
class TaskApiTest : IntegrationTest() {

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
    private lateinit var participants: TaskParticipantRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var owner: UserEntity
    private lateinit var friend: UserEntity
    private lateinit var car: ProjectEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        owner = user("demo")
        friend = user("friend")
        user("stranger")
        val now = Instant.now()
        car = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Mercedes-Benz", model = "E280", year = 1998, fuelType = FuelType.PETROL,
                colorHex = "#112233", createdAt = now, updatedAt = now,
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
    fun `member creates a task and joins it next to the owner`() {
        loggedIn("friend").post(
            tasksOf(car.id),
            """{ "category": "ENGINE", "title": "  Replace spark plugs ", "description": " ", "estimatedDurationMinutes": 90 }""",
        ).andExpect {
            status { isCreated() }
            jsonPath("$.projectId") { value(car.id.toString()) }
            jsonPath("$.category") { value("ENGINE") }
            jsonPath("$.title") { value("Replace spark plugs") }
            jsonPath("$.description") { value(null) }
            jsonPath("$.priority") { value("MEDIUM") }
            jsonPath("$.status") { value("READY") }
            jsonPath("$.sortOrder") { value(0) }
            jsonPath("$.estimatedDurationMinutes") { value(90) }
            jsonPath("$.itemCount") { value(0) }
            jsonPath("$.items") { isEmpty() }
            jsonPath("$.estimatedPartsCost") { value(0) }
            jsonPath("$.scheduledStartAt") { value(null) }
            jsonPath("$.participants[*].username") { value(mutableListOf("demo", "friend")) }
            jsonPath("$.createdBy.username") { value("friend") }
            jsonPath("$.project.brand") { value("Mercedes-Benz") }
            jsonPath("$.project.colorHex") { value("#112233") }
            jsonPath("$.project.myRole") { value("MEMBER") }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "START", "LEAVE")) }
        }
    }

    @Test
    fun `owner creates a task and is its only participant`() {
        loggedIn("demo").post(tasksOf(car.id), """{ "category": "EXTERIOR", "title": "Fix rust", "priority": "HIGH" }""")
            .andExpect {
                status { isCreated() }
                jsonPath("$.priority") { value("HIGH") }
                jsonPath("$.participants[*].username") { value(mutableListOf("demo")) }
                jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "DELETE", "SCHEDULE", "START")) }
            }
        val task = tasks.findAll().single()
        assertEquals(listOf(owner.id), participants.findAll().map { it.userId })
        assertEquals(owner.id, task.createdBy)
    }

    @Test
    fun `new tasks are appended to the end of their category`() {
        val browser = loggedIn("demo")
        val a = create(browser, "EXTERIOR", "A")
        val b = create(browser, "EXTERIOR", "B")
        val c = create(browser, "ENGINE", "C")

        assertEquals(listOf(0, 1, 0), listOf(a, b, c).map { tasks.findById(it).get().sortOrder })
    }

    @Test
    fun `list hides completed tasks by default, orders by category and sortOrder, and pages`() {
        val browser = loggedIn("demo")
        val engine = create(browser, "ENGINE", "Engine")
        val ext1 = create(browser, "EXTERIOR", "Exterior 1")
        val interior = create(browser, "INTERIOR", "Interior")
        val ext2 = create(browser, "EXTERIOR", "Exterior 2")
        val done = create(browser, "EXTERIOR", "Done")
        setStatus(done, TaskStatus.COMPLETED)
        addItem(ext1, available = true)
        addItem(ext1, available = false)

        browser.get(tasksOf(car.id)).andExpect {
            status { isOk() }
            jsonPath("$.items[*].id") { value(mutableListOf(ext1, ext2, interior, engine).map(UUID::toString)) }
            jsonPath("$.items[0].itemCount") { value(2) }
            jsonPath("$.items[0].availableItemCount") { value(1) }
            jsonPath("$.items[0].participants[*].username") { value(mutableListOf("demo")) }
            jsonPath("$.items[1].itemCount") { value(0) }
            jsonPath("$.page") { value(0) }
            jsonPath("$.size") { value(50) }
            jsonPath("$.totalItems") { value(4) }
            jsonPath("$.totalPages") { value(1) }
        }
        browser.get("${tasksOf(car.id)}?category=EXTERIOR").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(ext1, ext2).map(UUID::toString)) }
        }
        browser.get("${tasksOf(car.id)}?size=3&page=1").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(engine.toString())) }
            jsonPath("$.totalItems") { value(4) }
            jsonPath("$.totalPages") { value(2) }
        }
        browser.get("${tasksOf(car.id)}?status=COMPLETED").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(done.toString())) }
            jsonPath("$.items[0].status") { value("COMPLETED") }
        }
        browser.get("${tasksOf(car.id)}?status=COMPLETED,READY&category=EXTERIOR").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(ext1, ext2, done).map(UUID::toString)) }
        }
        browser.get("${tasksOf(car.id)}?status=TODO").andExpect { jsonPath("$.totalItems") { value(0) } }
    }

    @Test
    fun `only completed tasks are ordered by last change, newest first`() {
        val browser = loggedIn("demo")
        val older = create(browser, "EXTERIOR", "Older")
        val newer = create(browser, "ENGINE", "Newer")
        setStatus(older, TaskStatus.COMPLETED, Instant.parse("2026-01-01T00:00:00Z"))
        setStatus(newer, TaskStatus.COMPLETED, Instant.parse("2026-02-01T00:00:00Z"))

        browser.get("${tasksOf(car.id)}?status=COMPLETED").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(newer, older).map(UUID::toString)) }
        }
    }

    @Test
    fun `invalid list parameters`() {
        val browser = loggedIn("demo")
        browser.get("${tasksOf(car.id)}?size=101").andExpectError(400, "VALIDATION_ERROR")
        browser.get("${tasksOf(car.id)}?size=0").andExpectError(400, "VALIDATION_ERROR")
        browser.get("${tasksOf(car.id)}?page=-1").andExpectError(400, "VALIDATION_ERROR")
        browser.get("${tasksOf(car.id)}?status=DONE").andExpectError(400, "MALFORMED_REQUEST")
        browser.get("${tasksOf(car.id)}?category=WHEELS").andExpectError(400, "MALFORMED_REQUEST")
    }

    @Test
    fun `car detail and car list count tasks`() {
        val browser = loggedIn("demo")
        create(browser, "EXTERIOR", "A")
        create(browser, "EXTERIOR", "B")
        setStatus(create(browser, "ENGINE", "C"), TaskStatus.COMPLETED)

        browser.get("/api/v1/projects/${car.id}").andExpect {
            jsonPath("$.taskCounts.READY") { value(2) }
            jsonPath("$.taskCounts.COMPLETED") { value(1) }
            jsonPath("$.taskCounts.TODO") { value(0) }
        }
        browser.get("/api/v1/projects").andExpect { jsonPath("$[0].openTaskCount") { value(2) } }
    }

    @Test
    fun `task detail lists items and the estimated parts cost`() {
        val browser = loggedIn("friend")
        val id = create(browser, "ENGINE", "Spark plugs")
        addItem(id, available = true, type = TaskItemType.TOOL, unitPrice = BigDecimal("99.00"))
        addItem(id, available = false, quantity = BigDecimal("6"), unitPrice = BigDecimal("8.25"))
        addItem(id, available = true, unitPrice = null)

        browser.get("/api/v1/tasks/$id").andExpect {
            status { isOk() }
            jsonPath("$.items[*].type") { value(mutableListOf("PART", "PART", "TOOL")) }
            jsonPath("$.itemCount") { value(3) }
            jsonPath("$.availableItemCount") { value(2) }
            jsonPath("$.estimatedPartsCost") { value(49.5) }
            jsonPath("$.allowedActions") { value(mutableListOf("EDIT", "SCHEDULE", "START", "LEAVE")) }
        }
    }

    @Test
    fun `member updates the full task, and moving category appends it`() {
        val browser = loggedIn("friend")
        create(browser, "INTERIOR", "Seat")
        val id = create(browser, "EXTERIOR", "Rust")

        browser.put(
            "/api/v1/tasks/$id",
            """{ "category": "INTERIOR", "title": "Rust inside", "description": "Floor pan", "priority": "LOW" }""",
        ).andExpect {
            status { isOk() }
            jsonPath("$.category") { value("INTERIOR") }
            jsonPath("$.title") { value("Rust inside") }
            jsonPath("$.description") { value("Floor pan") }
            jsonPath("$.priority") { value("LOW") }
            jsonPath("$.sortOrder") { value(1) }
            jsonPath("$.estimatedDurationMinutes") { value(null) }
        }
        browser.put("/api/v1/tasks/$id", """{ "category": "INTERIOR", "title": "Rust inside" }""")
            .andExpect {
                jsonPath("$.priority") { value("MEDIUM") }
                jsonPath("$.sortOrder") { value(1) }
            }
    }

    @Test
    fun `completed tasks cannot be edited, but the owner can delete them`() {
        val id = create(loggedIn("demo"), "ENGINE", "Done")
        setStatus(id, TaskStatus.COMPLETED)

        loggedIn("friend").put("/api/v1/tasks/$id", """{ "category": "ENGINE", "title": "Again" }""")
            .andExpectError(422, "TASK_COMPLETED")
        loggedIn("friend").get("/api/v1/tasks/$id").andExpect { jsonPath("$.allowedActions") { isEmpty() } }
        loggedIn("demo").delete("/api/v1/tasks/$id").andExpect { status { isNoContent() } }
        assertFalse(tasks.existsById(id))
    }

    @Test
    fun `only the owner deletes tasks, and items and participants go with them`() {
        val id = create(loggedIn("friend"), "ENGINE", "Timing belt")
        addItem(id, available = false)

        loggedIn("friend").delete("/api/v1/tasks/$id").andExpectError(403, "PROJECT_OWNER_REQUIRED")
        loggedIn("demo").delete("/api/v1/tasks/$id").andExpect { status { isNoContent() } }

        assertEquals(0, tasks.count())
        assertEquals(0, items.count())
        assertEquals(0, participants.count())
        loggedIn("demo").get("/api/v1/tasks/$id").andExpectError(404, "TASK_NOT_FOUND")
    }

    @Test
    fun `reorder takes every open task of the category exactly once`() {
        val browser = loggedIn("friend")
        val a = create(browser, "EXTERIOR", "A")
        val b = create(browser, "EXTERIOR", "B")
        val c = create(browser, "EXTERIOR", "C")
        val done = create(browser, "EXTERIOR", "Done")
        val engine = create(browser, "ENGINE", "Engine")
        setStatus(done, TaskStatus.COMPLETED)

        browser.put(orderOf(car.id), reorder("EXTERIOR", c, a, b)).andExpect { status { isNoContent() } }
        browser.get("${tasksOf(car.id)}?category=EXTERIOR").andExpect {
            jsonPath("$.items[*].id") { value(mutableListOf(c, a, b).map(UUID::toString)) }
        }

        for (body in listOf(
            reorder("EXTERIOR", c, a),
            reorder("EXTERIOR", c, a, b, b),
            reorder("EXTERIOR", c, a, b, done),
            reorder("EXTERIOR", c, a, engine),
            reorder("ENGINE", c, a, b),
        )) {
            browser.put(orderOf(car.id), body).andExpectError(400, "VALIDATION_ERROR")
                .andExpect { jsonPath("$.details.taskIds") { exists() } }
        }
        assertEquals(listOf(1, 2, 0), listOf(a, b, c).map { tasks.findById(it).get().sortOrder })
    }

    @Test
    fun `non-members see neither the car's tasks nor a task by id`() {
        val id = create(loggedIn("demo"), "ENGINE", "Secret")
        val browser = loggedIn("stranger")

        browser.get(tasksOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        browser.post(tasksOf(car.id), """{ "category": "ENGINE", "title": "X" }""").andExpectError(404, "PROJECT_NOT_FOUND")
        browser.put(orderOf(car.id), reorder("ENGINE", id)).andExpectError(404, "PROJECT_NOT_FOUND")
        browser.get("/api/v1/tasks/$id").andExpectError(404, "TASK_NOT_FOUND")
        browser.put("/api/v1/tasks/$id", """{ "category": "ENGINE", "title": "X" }""").andExpectError(404, "TASK_NOT_FOUND")
        browser.delete("/api/v1/tasks/$id").andExpectError(404, "TASK_NOT_FOUND")
        browser.get("/api/v1/tasks/${UUID.randomUUID()}").andExpectError(404, "TASK_NOT_FOUND")
        assertEquals("Secret", tasks.findById(id).get().title)
    }

    @Test
    fun `invalid task input`() {
        val browser = loggedIn("demo")
        browser.post(
            tasksOf(car.id),
            """{ "category": "ENGINE", "title": " ", "description": "${"x".repeat(DESCRIPTION_MAX_LENGTH + 1)}",
                 "estimatedDurationMinutes": 0 }""",
        ).andExpectError(400, "VALIDATION_ERROR").andExpect {
            jsonPath("$.details.title") { exists() }
            jsonPath("$.details.description") { exists() }
            jsonPath("$.details.estimatedDurationMinutes") { exists() }
        }
        browser.post(tasksOf(car.id), """{ "category": "ENGINE", "title": "${"x".repeat(201)}" }""")
            .andExpectError(400, "VALIDATION_ERROR")
        browser.post(tasksOf(car.id), """{ "category": "ENGINE", "title": "X", "estimatedDurationMinutes": 10081 }""")
            .andExpectError(400, "VALIDATION_ERROR")
        browser.post(tasksOf(car.id), """{ "title": "No category" }""").andExpectError(400, "MALFORMED_REQUEST")
        browser.post(tasksOf(car.id), """{ "category": "WHEELS", "title": "X" }""").andExpectError(400, "MALFORMED_REQUEST")
        browser.post(tasksOf(car.id), """{ "category": "ENGINE", "title": "X", "priority": "URGENT" }""")
            .andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(0, tasks.count())
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        browser.get(tasksOf(car.id)).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.get("/api/v1/tasks/${UUID.randomUUID()}").andExpectError(401, "AUTHENTICATION_REQUIRED")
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

    private fun create(browser: Browser, category: String, title: String): UUID {
        val body = browser.post(tasksOf(car.id), """{ "category": "$category", "title": "$title" }""")
            .andExpect { status { isCreated() } }
            .andReturn().response.contentAsString
        return UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(body)!!.groupValues[1])
    }

    /** Statuses other than READY need FIX-031/040 endpoints; set them directly for list and immutability tests. */
    private fun setStatus(taskId: UUID, status: TaskStatus, updatedAt: Instant = Instant.now()) {
        val task = tasks.findById(taskId).get()
        task.status = status
        task.updatedAt = updatedAt
        tasks.save(task)
    }

    /** Inserted directly so these tests do not depend on the item endpoints (TaskItemApiTest covers those). */
    private fun addItem(
        taskId: UUID,
        available: Boolean,
        type: TaskItemType = TaskItemType.PART,
        quantity: BigDecimal = BigDecimal.ONE,
        unitPrice: BigDecimal? = null,
    ) {
        val now = Instant.now()
        items.save(
            TaskItemEntity(
                taskId = taskId, type = type, name = "Item", quantity = quantity, unitPrice = unitPrice,
                available = available, sortOrder = items.count().toInt(), createdAt = now, updatedAt = now,
            ),
        )
    }

    private fun reorder(category: String, vararg ids: UUID) =
        """{ "category": "$category", "taskIds": [${ids.joinToString { "\"$it\"" }}] }"""

    companion object {
        private const val PASSWORD = "Password123"

        private fun tasksOf(projectId: UUID) = "/api/v1/projects/$projectId/tasks"

        private fun orderOf(projectId: UUID) = "/api/v1/projects/$projectId/tasks/order"
    }
}
