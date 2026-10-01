package com.fixbox.member

import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.support.IntegrationTest
import com.fixbox.support.andExpectError
import com.fixbox.task.TaskParticipantRepository
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Members of a car: list, remove, leave + participation cleanup (docs/api.md §7, domain.md §6, D-49). */
class MemberApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var participants: TaskParticipantRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private lateinit var owner: UserEntity
    private lateinit var friend: UserEntity
    private lateinit var other: UserEntity
    private lateinit var stranger: UserEntity
    private lateinit var car: ProjectEntity

    @BeforeEach
    fun setUp() {
        cleanUp()
        owner = user("demo")
        friend = user("friend")
        other = user("other")
        stranger = user("stranger")
        car = car(owner)
        val start = Instant.now().minus(Duration.ofDays(2))
        // "other" joined first, so the list is owner, other, friend.
        join(car, other, start)
        join(car, friend, start.plus(Duration.ofHours(1)))
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `members see the list with the owner first, then by joining order`() {
        loggedIn("friend").get(membersOf(car.id)).andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(3) }
            jsonPath("$[0].user.id") { value(owner.id.toString()) }
            jsonPath("$[0].user.username") { value("demo") }
            jsonPath("$[0].user.avatarThumbUrl") { value(null) }
            jsonPath("$[0].role") { value("OWNER") }
            jsonPath("$[0].joinedAt") { isString() }
            jsonPath("$[1].user.username") { value("other") }
            jsonPath("$[1].role") { value("MEMBER") }
            jsonPath("$[2].user.username") { value("friend") }
        }
    }

    @Test
    fun `non-members get PROJECT_NOT_FOUND on every member route`() {
        val browser = loggedIn("stranger")
        browser.get(membersOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        browser.delete(memberOf(car.id, friend.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        browser.post(leaveOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        loggedIn("demo").get(membersOf(UUID.randomUUID())).andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `owner removes a member, which also drops their task participations in that car only`() {
        val friendBrowser = loggedIn("friend")
        val taskId = createTask(friendBrowser, car)
        val otherCar = car(owner, model = "Accord")
        join(otherCar, friend, Instant.now())
        val otherTaskId = createTask(friendBrowser, otherCar)
        assertEquals(setOf(owner.id, friend.id), participantIds(taskId))

        loggedIn("demo").delete(memberOf(car.id, friend.id)).andExpect { status { isNoContent() } }

        assertNull(members.findByProjectIdAndUserId(car.id, friend.id))
        assertEquals(setOf(owner.id), participantIds(taskId))
        assertEquals(setOf(owner.id, friend.id), participantIds(otherTaskId))
        friendBrowser.get(membersOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `removing someone who is not a member answers MEMBER_NOT_FOUND`() {
        val demo = loggedIn("demo")
        demo.delete(memberOf(car.id, stranger.id)).andExpectError(404, "MEMBER_NOT_FOUND")
        demo.delete(memberOf(car.id, UUID.randomUUID())).andExpectError(404, "MEMBER_NOT_FOUND")
        demo.delete(memberOf(car.id, friend.id)).andExpect { status { isNoContent() } }
        demo.delete(memberOf(car.id, friend.id)).andExpectError(404, "MEMBER_NOT_FOUND")
    }

    @Test
    fun `owner cannot be removed and members cannot remove anyone`() {
        loggedIn("demo").delete(memberOf(car.id, owner.id)).andExpectError(422, "OWNER_CANNOT_LEAVE")
        val friendBrowser = loggedIn("friend")
        friendBrowser.delete(memberOf(car.id, other.id)).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        friendBrowser.delete(memberOf(car.id, friend.id)).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        assertNotNull(members.findByProjectIdAndUserId(car.id, other.id))
        assertNotNull(members.findByProjectIdAndUserId(car.id, owner.id))
    }

    @Test
    fun `member leaves the car and their task participations go too`() {
        val friendBrowser = loggedIn("friend")
        val taskId = createTask(friendBrowser, car)

        friendBrowser.post(leaveOf(car.id)).andExpect { status { isNoContent() } }

        assertNull(members.findByProjectIdAndUserId(car.id, friend.id))
        assertEquals(setOf(owner.id), participantIds(taskId))
        friendBrowser.post(leaveOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
    }

    @Test
    fun `owner cannot leave`() {
        loggedIn("demo").post(leaveOf(car.id)).andExpectError(422, "OWNER_CANNOT_LEAVE")
        assertNotNull(members.findByProjectIdAndUserId(car.id, owner.id))
    }

    private fun createTask(browser: Browser, project: ProjectEntity): UUID =
        idOf(
            browser.post("/api/v1/projects/${project.id}/tasks", """{ "category": "ENGINE", "title": "Timing belt" }""")
                .andExpect { status { isCreated() } }
                .andReturn().response.contentAsString,
        )

    private fun participantIds(taskId: UUID): Set<UUID> =
        participants.findAll().filter { it.taskId == taskId }.map { it.userId }.toSet()

    private fun join(project: ProjectEntity, user: UserEntity, joinedAt: Instant) {
        members.save(ProjectMemberEntity(projectId = project.id, userId = user.id, role = ProjectRole.MEMBER, joinedAt = joinedAt))
    }

    private fun car(owner: UserEntity, model: String = "Civic"): ProjectEntity {
        val now = Instant.now()
        val project = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Honda", model = model, year = 1996, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        // Joined after the members added in setUp, so "owner first" is not just joining order.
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

    private fun idOf(json: String): UUID = UUID.fromString(Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(json)!!.groupValues[1])

    companion object {
        private const val PASSWORD = "Password123"

        private fun membersOf(projectId: UUID) = "/api/v1/projects/$projectId/members"

        private fun memberOf(projectId: UUID, userId: UUID) = "/api/v1/projects/$projectId/members/$userId"

        private fun leaveOf(projectId: UUID) = "/api/v1/projects/$projectId/leave"
    }
}
