package com.fixbox.calendar

import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.task.TaskCategory
import com.fixbox.task.TaskEntity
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
import java.time.Instant

/** Global and per-car calendar, range validation and membership (docs/api.md §9, domain.md §10, D-45). */
class CalendarApiTest : IntegrationTest() {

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

    private lateinit var civic: ProjectEntity
    private lateinit var e280: ProjectEntity
    private lateinit var foreign: ProjectEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        val demo = user("demo")
        val friend = user("friend")
        val stranger = user("stranger")
        civic = car(demo, "Honda", "Civic", "#1E88E5")
        e280 = car(friend, "Mercedes", "E280", null)
        members.save(
            ProjectMemberEntity(projectId = e280.id, userId = demo.id, role = ProjectRole.MEMBER, joinedAt = Instant.now()),
        )
        foreign = car(stranger, "Seat", "Ibiza", null)
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        tasks.deleteAll()
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `global calendar lists scheduled tasks of all my cars in start order`() {
        val belt = task(e280, "Timing belt", TaskStatus.IN_PROGRESS, "2026-10-04T10:00:00Z", 120)
        val lights = task(civic, "Headlights", TaskStatus.SCHEDULED, "2026-10-03T16:00:00Z", 60)
        task(civic, "Not scheduled", TaskStatus.READY)
        task(civic, "Done", TaskStatus.COMPLETED)
        task(foreign, "Not my car", TaskStatus.SCHEDULED, "2026-10-03T09:00:00Z", 60)

        loggedIn("demo").get(calendar("2026-10-01T00:00:00Z", "2026-11-01T00:00:00Z")).andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[0].taskId") { value(lights.id.toString()) }
            jsonPath("$[0].title") { value("Headlights") }
            jsonPath("$[0].status") { value("SCHEDULED") }
            jsonPath("$[0].category") { value("EXTERIOR") }
            jsonPath("$[0].startAt") { value("2026-10-03T16:00:00Z") }
            jsonPath("$[0].durationMinutes") { value(60) }
            jsonPath("$[0].project.id") { value(civic.id.toString()) }
            jsonPath("$[0].project.brand") { value("Honda") }
            jsonPath("$[0].project.model") { value("Civic") }
            jsonPath("$[0].project.colorHex") { value("#1E88E5") }
            jsonPath("$[1].taskId") { value(belt.id.toString()) }
            jsonPath("$[1].status") { value("IN_PROGRESS") }
            jsonPath("$[1].durationMinutes") { value(120) }
            jsonPath("$[1].project.colorHex") { value(null) }
        }
    }

    @Test
    fun `range is from inclusive and to exclusive`() {
        task(civic, "At from", TaskStatus.SCHEDULED, "2026-10-01T00:00:00Z", 60)
        task(civic, "At to", TaskStatus.SCHEDULED, "2026-10-08T00:00:00Z", 60)
        task(civic, "Before from", TaskStatus.SCHEDULED, "2026-09-30T23:59:59Z", 60)

        loggedIn("demo").get(calendar("2026-10-01T00:00:00Z", "2026-10-08T00:00:00Z")).andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].title") { value("At from") }
        }
    }

    @Test
    fun `per car calendar shows only that car to its members`() {
        task(civic, "Headlights", TaskStatus.SCHEDULED, "2026-10-03T16:00:00Z", 60)
        task(e280, "Timing belt", TaskStatus.SCHEDULED, "2026-10-04T10:00:00Z", 60)
        val range = "?from=2026-10-01T00:00:00Z&to=2026-10-15T00:00:00Z"

        val friend = loggedIn("friend")
        friend.get("/api/v1/projects/${e280.id}/calendar$range").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].title") { value("Timing belt") }
        }
        friend.get("/api/v1/projects/${civic.id}/calendar$range").andExpectError(404, "PROJECT_NOT_FOUND")
        loggedIn("demo").get("/api/v1/projects/${foreign.id}/calendar$range").andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `range must be ordered and at most 62 days`() {
        val browser = loggedIn("demo")

        browser.get(calendar("2026-10-01T00:00:00Z", "2026-10-01T00:00:00Z"))
            .andExpectError(400, "VALIDATION_ERROR")
            .andExpect { jsonPath("$.details.to") { exists() } }
        browser.get(calendar("2026-10-02T00:00:00Z", "2026-10-01T00:00:00Z")).andExpectError(400, "VALIDATION_ERROR")
        browser.get(calendar("2026-10-01T00:00:00Z", "2026-12-02T00:00:01Z"))
            .andExpectError(400, "VALIDATION_ERROR")
            .andExpect { jsonPath("$.details.to") { exists() } }
        browser.get("/api/v1/projects/${civic.id}/calendar?from=2026-10-01T00:00:00Z&to=2026-09-01T00:00:00Z")
            .andExpectError(400, "VALIDATION_ERROR")

        browser.get(calendar("2026-10-01T00:00:00Z", "2026-12-02T00:00:00Z")).andExpect { status { isOk() } }
    }

    @Test
    fun `missing or unreadable parameters are malformed`() {
        val browser = loggedIn("demo")

        browser.get("/api/v1/calendar?from=2026-10-01T00:00:00Z").andExpectError(400, "MALFORMED_REQUEST")
        browser.get("/api/v1/calendar").andExpectError(400, "MALFORMED_REQUEST")
        browser.get(calendar("tomorrow", "2026-10-08T00:00:00Z")).andExpectError(400, "MALFORMED_REQUEST")
    }

    @Test
    fun `calendar needs a session`() {
        Browser(mockMvc).get(calendar("2026-10-01T00:00:00Z", "2026-10-08T00:00:00Z"))
            .andExpectError(401, "AUTHENTICATION_REQUIRED")
    }

    private fun task(
        project: ProjectEntity,
        title: String,
        status: TaskStatus,
        startAt: String? = null,
        durationMinutes: Int? = null,
    ): TaskEntity {
        val now = Instant.now()
        return tasks.save(
            TaskEntity(
                projectId = project.id,
                category = if (project.id == civic.id) TaskCategory.EXTERIOR else TaskCategory.ENGINE,
                title = title,
                status = status,
                sortOrder = 0,
                scheduledStartAt = startAt?.let(Instant::parse),
                scheduledDurationMinutes = durationMinutes,
                createdBy = project.ownerId,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun car(owner: UserEntity, brand: String, model: String, colorHex: String?): ProjectEntity {
        val now = Instant.now()
        val project = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = brand, model = model, year = 1996, fuelType = FuelType.PETROL,
                colorHex = colorHex, createdAt = now, updatedAt = now,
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

    companion object {
        private const val PASSWORD = "Password123"

        private fun calendar(from: String, to: String) = "/api/v1/calendar?from=$from&to=$to"
    }
}
