package com.fixbox.expense

import com.fixbox.project.FuelType
import com.fixbox.project.NOTES_MAX_LENGTH
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.task.TaskRepository
import com.fixbox.task.TaskStatus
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
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Expense endpoints and the car's cost summary (docs/api.md §10, domain.md §12 §13, D-58). */
class ExpenseApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var expenses: ExpenseRepository

    @Autowired
    private lateinit var tasks: TaskRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var car: ProjectEntity
    private lateinit var otherCar: ProjectEntity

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
                initialCost = BigDecimal("1500.00"), createdAt = now, updatedAt = now,
            ),
        )
        otherCar = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Mercedes-Benz", model = "E280", year = 1998, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        members.save(ProjectMemberEntity(projectId = car.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now))
        members.save(ProjectMemberEntity(projectId = car.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = now))
        members.save(ProjectMemberEntity(projectId = otherCar.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now))
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `owner creates an expense linked to a task, normalized`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser, car.id)

        browser.post(
            expensesOf(car.id),
            """{ "description": "  Timing belt kit ", "amount": 89.9, "expenseDate": "2026-09-28", "notes": " ",
                 "taskId": "$taskId" }""",
        ).andExpect {
            status { isCreated() }
            jsonPath("$.id") { exists() }
            jsonPath("$.description") { value("Timing belt kit") }
            jsonPath("$.amount") { value(89.9) }
            jsonPath("$.expenseDate") { value("2026-09-28") }
            jsonPath("$.notes") { value(null) }
            jsonPath("$.taskId") { value(taskId.toString()) }
            jsonPath("$.task.id") { value(taskId.toString()) }
            jsonPath("$.task.title") { value("Timing belt") }
            jsonPath("$.createdBy.username") { value("demo") }
            jsonPath("$.createdAt") { exists() }
        }
        assertEquals(BigDecimal("89.90"), expenses.findAll().single().amount)
    }

    @Test
    fun `members list expenses newest first, paginated`() {
        val owner = loggedIn("demo")
        add(owner, """{ "description": "Old", "amount": 10, "expenseDate": "2026-01-10" }""")
        add(owner, """{ "description": "New A", "amount": 20, "expenseDate": "2026-09-01" }""")
        add(owner, """{ "description": "New B", "amount": 30, "expenseDate": "2026-09-01" }""")
        add(owner, """{ "description": "Middle", "amount": 40, "expenseDate": "2026-05-01" }""")

        val friend = loggedIn("friend")
        friend.get(expensesOf(car.id)).andExpect {
            status { isOk() }
            jsonPath("$.items[*].description") { value(mutableListOf("New B", "New A", "Middle", "Old")) }
            jsonPath("$.items[0].task") { value(null) }
            jsonPath("$.page") { value(0) }
            jsonPath("$.size") { value(20) }
            jsonPath("$.totalItems") { value(4) }
            jsonPath("$.totalPages") { value(1) }
        }
        friend.get("${expensesOf(car.id)}?page=1&size=3").andExpect {
            jsonPath("$.items[*].description") { value(mutableListOf("Old")) }
            jsonPath("$.totalPages") { value(2) }
        }
        friend.get("${expensesOf(car.id)}?size=101").andExpectError(400, "VALIDATION_ERROR")
        loggedIn("demo").get(expensesOf(otherCar.id)).andExpect { jsonPath("$.totalItems") { value(0) } }
    }

    @Test
    fun `full update replaces every field, and delete removes it`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser, car.id)
        val id = add(
            browser,
            """{ "description": "Belt", "amount": 10, "expenseDate": "2026-09-01", "notes": "OEM", "taskId": "$taskId" }""",
        )

        browser.put(expenseOf(id), """{ "description": "Belt and pump", "amount": 12.5, "expenseDate": "2026-09-02" }""")
            .andExpect {
                status { isOk() }
                jsonPath("$.description") { value("Belt and pump") }
                jsonPath("$.amount") { value(12.5) }
                jsonPath("$.expenseDate") { value("2026-09-02") }
                jsonPath("$.notes") { value(null) }
                jsonPath("$.taskId") { value(null) }
                jsonPath("$.task") { value(null) }
            }

        browser.delete(expenseOf(id)).andExpect { status { isNoContent() } }
        assertEquals(0, expenses.count())
        browser.delete(expenseOf(id)).andExpectError(404, "EXPENSE_NOT_FOUND")
    }

    @Test
    fun `the car's cost summary adds the expenses to the initial cost`() {
        val browser = loggedIn("demo")
        add(browser, """{ "description": "A", "amount": 0.1, "expenseDate": "2026-09-01" }""")
        add(browser, """{ "description": "B", "amount": 0.2, "expenseDate": "2026-09-01" }""")
        add(browser, """{ "description": "C", "amount": 1000, "expenseDate": "2026-09-01" }""")

        loggedIn("friend").get("/api/v1/projects/${car.id}").andExpect {
            jsonPath("$.costSummary.initialCost") { value(1500.0) }
            jsonPath("$.costSummary.partsTotal") { value(0.0) }
            jsonPath("$.costSummary.expensesTotal") { value(1000.3) }
            jsonPath("$.costSummary.totalInvested") { value(2500.3) }
        }
        browser.get("/api/v1/projects/${otherCar.id}").andExpect {
            jsonPath("$.costSummary.initialCost") { value(0.0) }
            jsonPath("$.costSummary.expensesTotal") { value(0.0) }
            jsonPath("$.costSummary.totalInvested") { value(0.0) }
        }
    }

    @Test
    fun `parts of completed tasks count in the total, tools and open tasks do not`() {
        val browser = loggedIn("demo")
        val done = createTask(browser, car.id)
        val open = createTask(browser, car.id)
        addItem(browser, done, """{ "type": "PART", "name": "Belt", "quantity": 2, "unitPrice": 10.25, "available": true }""")
        addItem(browser, done, """{ "type": "PART", "name": "Bolts", "quantity": 0.5, "unitPrice": 0.03, "available": true }""")
        addItem(browser, done, """{ "type": "PART", "name": "Free", "available": true }""")
        addItem(browser, done, """{ "type": "TOOL", "name": "Wrench", "unitPrice": 30, "available": true }""")
        addItem(browser, open, """{ "type": "PART", "name": "Pump", "unitPrice": 70 }""")
        add(browser, """{ "description": "Labour", "amount": 100, "expenseDate": "2026-09-01" }""")
        tasks.save(tasks.findById(done).get().apply { status = TaskStatus.COMPLETED })

        browser.get("/api/v1/projects/${car.id}").andExpect {
            jsonPath("$.costSummary.initialCost") { value(1500.0) }
            jsonPath("$.costSummary.partsTotal") { value(20.52) }
            jsonPath("$.costSummary.expensesTotal") { value(100.0) }
            jsonPath("$.costSummary.totalInvested") { value(1620.52) }
        }
    }

    @Test
    fun `deleting the linked task keeps the expense without a task`() {
        val browser = loggedIn("demo")
        val taskId = createTask(browser, car.id)
        val id = add(browser, """{ "description": "Belt", "amount": 10, "expenseDate": "2026-09-01", "taskId": "$taskId" }""")

        browser.delete("/api/v1/tasks/$taskId").andExpect { status { isNoContent() } }

        assertNull(expenses.findById(id).get().taskId)
        browser.get(expensesOf(car.id)).andExpect { jsonPath("$.items[0].task") { value(null) } }
    }

    @Test
    fun `the task must belong to the same car`() {
        val browser = loggedIn("demo")
        val otherTask = createTask(browser, otherCar.id)
        val ownTask = createTask(browser, car.id)
        val id = add(browser, """{ "description": "Belt", "amount": 10, "expenseDate": "2026-09-01" }""")

        for (taskId in listOf(otherTask, UUID.randomUUID())) {
            browser.post(
                expensesOf(car.id),
                """{ "description": "X", "amount": 1, "expenseDate": "2026-09-01", "taskId": "$taskId" }""",
            ).andExpectError(400, "VALIDATION_ERROR").andExpect { jsonPath("$.details.taskId") { exists() } }
            browser.put(expenseOf(id), """{ "description": "X", "amount": 1, "expenseDate": "2026-09-01", "taskId": "$taskId" }""")
                .andExpectError(400, "VALIDATION_ERROR")
        }
        browser.put(expenseOf(id), """{ "description": "X", "amount": 1, "expenseDate": "2026-09-01", "taskId": "$ownTask" }""")
            .andExpect { status { isOk() } }
        assertEquals(1, expenses.count())
    }

    @Test
    fun `members cannot write, non-members get 404`() {
        val id = add(loggedIn("demo"), """{ "description": "Belt", "amount": 10, "expenseDate": "2026-09-01" }""")
        val body = """{ "description": "X", "amount": 1, "expenseDate": "2026-09-01" }"""

        val friend = loggedIn("friend")
        friend.post(expensesOf(car.id), body).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        friend.put(expenseOf(id), body).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        friend.delete(expenseOf(id)).andExpectError(403, "PROJECT_OWNER_REQUIRED")

        val stranger = loggedIn("stranger")
        stranger.get(expensesOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        stranger.post(expensesOf(car.id), body).andExpectError(404, "PROJECT_NOT_FOUND")
        stranger.put(expenseOf(id), body).andExpectError(404, "EXPENSE_NOT_FOUND")
        stranger.delete(expenseOf(id)).andExpectError(404, "EXPENSE_NOT_FOUND")
        loggedIn("demo").put(expenseOf(UUID.randomUUID()), body).andExpectError(404, "EXPENSE_NOT_FOUND")

        val expense = expenses.findById(id).get()
        assertEquals("Belt", expense.description)
        assertEquals(LocalDate.parse("2026-09-01"), expense.expenseDate)
    }

    @Test
    fun `invalid expense input`() {
        val browser = loggedIn("demo")

        browser.post(
            expensesOf(car.id),
            """{ "description": " ", "amount": -1, "expenseDate": "2026-09-01",
                 "notes": "${"x".repeat(NOTES_MAX_LENGTH + 1)}" }""",
        ).andExpectError(400, "VALIDATION_ERROR").andExpect {
            jsonPath("$.details.description") { exists() }
            jsonPath("$.details.amount") { exists() }
            jsonPath("$.details.notes") { exists() }
        }
        for (body in listOf(
            """{ "description": "${"x".repeat(201)}", "amount": 1, "expenseDate": "2026-09-01" }""",
            """{ "description": "X", "amount": 1.555, "expenseDate": "2026-09-01" }""",
            """{ "description": "X", "amount": 12345678901, "expenseDate": "2026-09-01" }""",
        )) {
            browser.post(expensesOf(car.id), body).andExpectError(400, "VALIDATION_ERROR")
        }
        for (body in listOf(
            """{ "description": "X", "expenseDate": "2026-09-01" }""",
            """{ "description": "X", "amount": 1 }""",
            """{ "description": "X", "amount": 1, "expenseDate": "01/09/2026" }""",
        )) {
            browser.post(expensesOf(car.id), body).andExpectError(400, "MALFORMED_REQUEST")
        }
        assertEquals(0, expenses.count())
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        browser.get(expensesOf(car.id)).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.delete(expenseOf(UUID.randomUUID())).andExpectError(401, "AUTHENTICATION_REQUIRED")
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

    private fun createTask(browser: Browser, projectId: UUID): UUID =
        idOf(
            browser.post("/api/v1/projects/$projectId/tasks", """{ "category": "ENGINE", "title": "Timing belt" }""")
                .andExpect { status { isCreated() } }
                .andReturn().response.contentAsString,
        )

    private fun addItem(browser: Browser, taskId: UUID, json: String) {
        browser.post("/api/v1/tasks/$taskId/items", json).andExpect { status { isCreated() } }
    }

    private fun add(browser: Browser, json: String): UUID =
        idOf(browser.post(expensesOf(car.id), json).andExpect { status { isCreated() } }.andReturn().response.contentAsString)

    private fun idOf(json: String): UUID = UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1])

    companion object {
        private const val PASSWORD = "Password123"

        private fun expensesOf(projectId: UUID) = "/api/v1/projects/$projectId/expenses"

        private fun expenseOf(expenseId: UUID) = "/api/v1/expenses/$expenseId"
    }
}
