package com.fixbox.project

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
import java.time.Year
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** `/projects` CRUD and permissions (docs/api.md §6, domain.md §4 §13). */
class ProjectApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var owner: UserEntity
    private lateinit var friend: UserEntity

    @BeforeEach
    fun createUsers() {
        cleanUp()
        owner = user("demo")
        friend = user("friend")
        user("stranger")
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `owner creates a car and becomes its owner member`() {
        loggedIn("demo").post(PROJECTS, E280).andExpect {
            status { isCreated() }
            jsonPath("$.brand") { value("Mercedes-Benz") }
            jsonPath("$.model") { value("E280") }
            jsonPath("$.version") { value("E280") }
            jsonPath("$.year") { value(1998) }
            jsonPath("$.fuelType") { value("PETROL") }
            jsonPath("$.chassis") { value("W210") }
            jsonPath("$.bodyType") { value(null) }
            jsonPath("$.colorHex") { value("#AABBCC") }
            jsonPath("$.initialCost") { value(3500.5) }
            jsonPath("$.myRole") { value("OWNER") }
            jsonPath("$.owner.id") { value(owner.id.toString()) }
            jsonPath("$.owner.username") { value("demo") }
            jsonPath("$.memberCount") { value(1) }
            jsonPath("$.taskCounts.TODO") { value(0) }
            jsonPath("$.taskCounts.IN_PROGRESS") { value(0) }
            jsonPath("$.costSummary.initialCost") { value(3500.5) }
            jsonPath("$.costSummary.expensesTotal") { value(0) }
            jsonPath("$.costSummary.totalInvested") { value(3500.5) }
            jsonPath("$.images") { isEmpty() }
        }

        val project = projects.findAll().single()
        assertEquals(owner.id, project.ownerId)
        assertNull(project.bodyType, "blank optional strings are stored as null")
        val membership = members.findByProjectIdAndUserId(project.id, owner.id)!!
        assertEquals(ProjectRole.OWNER, membership.role)
    }

    @Test
    fun `list shows the cars I own or joined, newest first, with my role`() {
        val first = createCar("demo", """{ "brand": "Honda", "model": "Civic", "year": 1996, "fuelType": "PETROL" }""")
        val second = createCar("demo", E280)
        join(first, friend)
        createCar("stranger", """{ "brand": "Seat", "model": "Ibiza", "year": 2001, "fuelType": "DIESEL" }""")

        loggedIn("demo").get(PROJECTS).andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[0].id") { value(second.toString()) }
            jsonPath("$[1].id") { value(first.toString()) }
            jsonPath("$[0].myRole") { value("OWNER") }
            jsonPath("$[0].mainImage") { value(null) }
            jsonPath("$[0].openTaskCount") { value(0) }
        }
        loggedIn("friend").get(PROJECTS).andExpect {
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].id") { value(first.toString()) }
            jsonPath("$[0].myRole") { value("MEMBER") }
        }
    }

    @Test
    fun `member sees the car but cannot edit or delete it`() {
        val id = createCar("demo", E280)
        join(id, friend)
        val browser = loggedIn("friend")

        browser.get("$PROJECTS/$id").andExpect {
            status { isOk() }
            jsonPath("$.myRole") { value("MEMBER") }
            jsonPath("$.memberCount") { value(2) }
            jsonPath("$.owner.username") { value("demo") }
        }
        browser.put("$PROJECTS/$id", E280).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        browser.delete("$PROJECTS/$id").andExpectError(403, "PROJECT_OWNER_REQUIRED")
        assertEquals(1, projects.count())
    }

    @Test
    fun `non-member gets 404 for an existing car, like for a missing one`() {
        val id = createCar("demo", E280)
        val browser = loggedIn("stranger")

        browser.get("$PROJECTS/$id").andExpectError(404, "PROJECT_NOT_FOUND")
        browser.put("$PROJECTS/$id", E280).andExpectError(404, "PROJECT_NOT_FOUND")
        browser.delete("$PROJECTS/$id").andExpectError(404, "PROJECT_NOT_FOUND")
        browser.get("$PROJECTS/${UUID.randomUUID()}").andExpectError(404, "PROJECT_NOT_FOUND")
        browser.get("$PROJECTS/not-a-uuid").andExpectError(400, "MALFORMED_REQUEST")
    }

    @Test
    fun `owner updates the full object`() {
        val id = createCar("demo", E280)
        loggedIn("demo").put(
            "$PROJECTS/$id",
            """{ "brand": "Mercedes-Benz", "model": "E320", "year": 1999, "fuelType": "DIESEL", "mileageKm": 250000 }""",
        ).andExpect {
            status { isOk() }
            jsonPath("$.model") { value("E320") }
            jsonPath("$.fuelType") { value("DIESEL") }
            jsonPath("$.mileageKm") { value(250000) }
            jsonPath("$.chassis") { value(null) }
            jsonPath("$.initialCost") { value(null) }
            jsonPath("$.costSummary.totalInvested") { value(0) }
        }
        val project = projects.findById(id).get()
        assertEquals("E320", project.model)
        assertNull(project.chassis)
    }

    @Test
    fun `owner deletes the car and its memberships`() {
        val id = createCar("demo", E280)
        join(id, friend)
        loggedIn("demo").delete("$PROJECTS/$id").andExpect { status { isNoContent() } }

        assertFalse(projects.existsById(id))
        assertEquals(0, members.count())
        loggedIn("friend").get("$PROJECTS/$id").andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `invalid input is a validation error with details`() {
        val browser = loggedIn("demo")
        val nextYear = Year.now().value + 1
        browser.post(PROJECTS, """{ "brand": "Audi", "model": "A4", "year": $nextYear, "fuelType": "PETROL" }""")
            .andExpect { status { isCreated() } }

        val tooLongNotes = "x".repeat(NOTES_MAX_LENGTH + 1)
        browser.post(
            PROJECTS,
            """{ "brand": " ", "model": "A4", "year": ${nextYear + 1}, "fuelType": "PETROL", "powerHp": -1,
                 "colorHex": "red", "initialCost": 10.123, "notes": "$tooLongNotes" }""",
        ).andExpectError(400, "VALIDATION_ERROR").andExpect {
            jsonPath("$.details.brand") { exists() }
            jsonPath("$.details.year") { exists() }
            jsonPath("$.details.powerHp") { exists() }
            jsonPath("$.details.colorHex") { exists() }
            jsonPath("$.details.initialCost") { exists() }
            jsonPath("$.details.notes") { exists() }
        }
        browser.post(PROJECTS, """{ "brand": "Audi", "model": "A4", "year": 1899, "fuelType": "PETROL" }""")
            .andExpectError(400, "VALIDATION_ERROR")
        browser.post(PROJECTS, """{ "brand": "Audi", "model": "A4", "year": 2000, "fuelType": "STEAM" }""")
            .andExpectError(400, "MALFORMED_REQUEST")
        browser.post(PROJECTS, """{ "brand": "Audi", "model": "A4", "fuelType": "PETROL" }""")
            .andExpectError(400, "MALFORMED_REQUEST")
        assertEquals(1, projects.count())
    }

    @Test
    fun `requires a session`() {
        val browser = Browser(mockMvc).apply { fetchCsrfToken() }
        browser.get(PROJECTS).andExpectError(401, "AUTHENTICATION_REQUIRED")
        browser.post(PROJECTS, E280).andExpectError(401, "AUTHENTICATION_REQUIRED")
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

    private fun createCar(username: String, json: String): UUID {
        val body = loggedIn(username).post(PROJECTS, json)
            .andExpect { status { isCreated() } }
            .andReturn().response.contentAsString
        return UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(body)!!.groupValues[1])
    }

    private fun join(projectId: UUID, user: UserEntity) {
        members.save(
            ProjectMemberEntity(projectId = projectId, userId = user.id, role = ProjectRole.MEMBER, joinedAt = Instant.now()),
        )
    }

    companion object {
        private const val PROJECTS = "/api/v1/projects"
        private const val PASSWORD = "Password123"
        private val E280 =
            """{ "brand": " Mercedes-Benz ", "model": "E280", "version": "E280", "year": 1998, "powerHp": 204,
                 "displacementCc": 2799, "fuelType": "PETROL", "chassis": "W210", "bodyType": "  ",
                 "colorHex": "#aabbcc", "initialCost": 3500.50, "notes": "Daily driver" }"""
    }
}
