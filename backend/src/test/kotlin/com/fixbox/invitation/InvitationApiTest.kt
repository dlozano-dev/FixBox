package com.fixbox.invitation

import com.fixbox.common.security.SecureTokens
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
import org.springframework.test.web.servlet.get
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Invitation links: create, list, revoke, public preview, accept (docs/api.md §7, domain.md §6, D-48). */
class InvitationApiTest : IntegrationTest() {

    @Autowired
    private lateinit var users: UserRepository

    @Autowired
    private lateinit var projects: ProjectRepository

    @Autowired
    private lateinit var members: ProjectMemberRepository

    @Autowired
    private lateinit var invitations: ProjectInvitationRepository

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
        car = car(owner)
        members.save(
            ProjectMemberEntity(projectId = car.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = Instant.now()),
        )
    }

    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        invitations.deleteAll()
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `owner creates a 7-day link that only stores the token hash`() {
        val json = loggedIn("demo").post(invitationsOf(car.id)).andExpect {
            status { isCreated() }
            jsonPath("$.id") { isString() }
            jsonPath("$.url") { value(org.hamcrest.Matchers.startsWith("http://localhost:5173/invite/")) }
        }.andReturn().response.contentAsString
        val token = tokenOf(json)
        assertEquals(43, token.length)

        val saved = invitations.findAll().single()
        assertContentEquals(SecureTokens.hash(token), saved.tokenHash)
        assertEquals(owner.id, saved.createdBy)
        assertNull(saved.revokedAt)
        assertEquals(Duration.ofDays(7), Duration.between(saved.createdAt, saved.expiresAt))
    }

    @Test
    fun `list shows active links only, newest first, without tokens`() {
        val browser = loggedIn("demo")
        val first = idOf(browser.post(invitationsOf(car.id)).andReturn().response.contentAsString)
        val revoked = idOf(browser.post(invitationsOf(car.id)).andReturn().response.contentAsString)
        browser.delete("${invitationsOf(car.id)}/$revoked").andExpect { status { isNoContent() } }
        invitation(expiresAt = Instant.now().minusSeconds(60))
        // Make the order deterministic: the first link is older.
        invitations.save(invitations.findById(first).get().let { copyCreatedAt(it, Instant.now().minusSeconds(3600)) })
        val newest = idOf(browser.post(invitationsOf(car.id)).andReturn().response.contentAsString)

        browser.get(invitationsOf(car.id)).andExpect {
            status { isOk() }
            jsonPath("$[*].id") { value(mutableListOf(newest.toString(), first.toString())) }
            jsonPath("$[0].url") { doesNotExist() }
            jsonPath("$[0].createdAt") { isString() }
            jsonPath("$[0].expiresAt") { isString() }
        }
    }

    @Test
    fun `members cannot manage invitations and strangers do not see the car`() {
        val invitationId = invitation().first.id
        val member = loggedIn("friend")
        member.get(invitationsOf(car.id)).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        member.post(invitationsOf(car.id)).andExpectError(403, "PROJECT_OWNER_REQUIRED")
        member.delete("${invitationsOf(car.id)}/$invitationId").andExpectError(403, "PROJECT_OWNER_REQUIRED")

        val stranger = loggedIn("stranger")
        stranger.get(invitationsOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        stranger.post(invitationsOf(car.id)).andExpectError(404, "PROJECT_NOT_FOUND")
        stranger.delete("${invitationsOf(car.id)}/$invitationId").andExpectError(404, "PROJECT_NOT_FOUND")
        assertEquals(1, invitations.count())
    }

    @Test
    fun `revoke is idempotent and only finds links of the same car`() {
        val (invitation, token) = invitation()
        val browser = loggedIn("demo")
        browser.delete("${invitationsOf(car.id)}/${invitation.id}").andExpect { status { isNoContent() } }
        val revokedAt = assertNotNull(invitations.findById(invitation.id).get().revokedAt)
        browser.delete("${invitationsOf(car.id)}/${invitation.id}").andExpect { status { isNoContent() } }
        assertEquals(revokedAt, invitations.findById(invitation.id).get().revokedAt)

        val otherCar = car(owner)
        browser.delete("${invitationsOf(otherCar.id)}/${invitation.id}").andExpectError(404, "INVITATION_NOT_FOUND")
        browser.delete("${invitationsOf(car.id)}/${UUID.randomUUID()}").andExpectError(404, "INVITATION_NOT_FOUND")

        loggedIn("stranger").post(acceptOf(token)).andExpectError(422, "INVITATION_REVOKED")
    }

    @Test
    fun `logged-out preview shows the car and owner without membership`() {
        mockMvc.get(previewOf(invitation().second)).andExpect {
            status { isOk() }
            jsonPath("$.project.brand") { value("Honda") }
            jsonPath("$.project.model") { value("Civic") }
            jsonPath("$.project.year") { value(1996) }
            jsonPath("$.project.mainImageThumbUrl") { value(null) }
            jsonPath("$.project.id") { doesNotExist() }
            jsonPath("$.owner.username") { value("demo") }
            jsonPath("$.expiresAt") { isString() }
            jsonPath("$.alreadyMember") { value(null) }
        }
    }

    @Test
    fun `logged-in preview tells whether I am already a member`() {
        val token = invitation().second
        loggedIn("friend").get(previewOf(token)).andExpect { jsonPath("$.alreadyMember") { value(true) } }
        loggedIn("stranger").get(previewOf(token)).andExpect { jsonPath("$.alreadyMember") { value(false) } }
    }

    @Test
    fun `preview fails for unknown, revoked and expired links, revoked first`() {
        mockMvc.get(previewOf(SecureTokens.generate())).andExpectError(404, "INVITATION_NOT_FOUND")
        mockMvc.get(previewOf(invitation(expiresAt = Instant.now().minusSeconds(1)).second))
            .andExpectError(422, "INVITATION_EXPIRED")
        mockMvc.get(previewOf(invitation(revokedAt = Instant.now()).second)).andExpectError(422, "INVITATION_REVOKED")
        mockMvc.get(previewOf(invitation(expiresAt = Instant.now().minusSeconds(1), revokedAt = Instant.now()).second))
            .andExpectError(422, "INVITATION_REVOKED")
    }

    @Test
    fun `accepting makes me a member, twice is a no-op, and the link stays reusable`() {
        val token = invitation().second
        val stranger = loggedIn("stranger")
        repeat(2) {
            stranger.post(acceptOf(token)).andExpect {
                status { isOk() }
                jsonPath("$.projectId") { value(car.id.toString()) }
            }
        }
        val strangerId = users.findAll().single { it.username == "stranger" }.id
        assertEquals(ProjectRole.MEMBER, members.findByProjectIdAndUserId(car.id, strangerId)?.role)
        assertEquals(3, members.countByProjectId(car.id))
        stranger.get("/api/v1/projects/${car.id}").andExpect { status { isOk() } }

        // Owner and existing members: success, role unchanged.
        loggedIn("demo").post(acceptOf(token)).andExpect { status { isOk() } }
        loggedIn("friend").post(acceptOf(token)).andExpect { status { isOk() } }
        assertEquals(ProjectRole.OWNER, members.findByProjectIdAndUserId(car.id, owner.id)?.role)
        assertEquals(3, members.countByProjectId(car.id))
    }

    @Test
    fun `accept fails for unknown and expired links and needs a session`() {
        val stranger = loggedIn("stranger")
        stranger.post(acceptOf(SecureTokens.generate())).andExpectError(404, "INVITATION_NOT_FOUND")
        stranger.post(acceptOf(invitation(expiresAt = Instant.now().minusSeconds(1)).second))
            .andExpectError(422, "INVITATION_EXPIRED")

        val anonymous = Browser(mockMvc).apply { fetchCsrfToken() }
        anonymous.post(acceptOf(invitation().second)).andExpectError(401, "AUTHENTICATION_REQUIRED")
        assertEquals(2, members.countByProjectId(car.id))
    }

    @Test
    fun `accept is rate limited to 20 per hour`() {
        val stranger = loggedIn("stranger")
        repeat(20) { stranger.post(acceptOf("unknown-$it")).andExpectError(404, "INVITATION_NOT_FOUND") }
        stranger.post(acceptOf(invitation().second)).andExpectError(429, "RATE_LIMITED")
    }

    @Test
    fun `deleting the car deletes its invitations`() {
        invitation()
        loggedIn("demo").delete("/api/v1/projects/${car.id}").andExpect { status { isNoContent() } }
        assertEquals(0, invitations.count())
    }

    /** Inserts a link directly (to control expiry/revocation) and returns it with its raw token. */
    private fun invitation(
        expiresAt: Instant = Instant.now().plus(Duration.ofDays(7)),
        revokedAt: Instant? = null,
    ): Pair<ProjectInvitationEntity, String> {
        val token = SecureTokens.generate()
        val saved = invitations.save(
            ProjectInvitationEntity(
                projectId = car.id,
                createdBy = owner.id,
                tokenHash = SecureTokens.hash(token),
                expiresAt = expiresAt,
                revokedAt = revokedAt,
                createdAt = Instant.now(),
            ),
        )
        return saved to token
    }

    private fun copyCreatedAt(entity: ProjectInvitationEntity, createdAt: Instant) =
        ProjectInvitationEntity(
            id = entity.id,
            projectId = entity.projectId,
            createdBy = entity.createdBy,
            tokenHash = entity.tokenHash,
            expiresAt = entity.expiresAt,
            revokedAt = entity.revokedAt,
            createdAt = createdAt,
        )

    private fun car(owner: UserEntity): ProjectEntity {
        val now = Instant.now()
        val project = projects.save(
            ProjectEntity(
                ownerId = owner.id, brand = "Honda", model = "Civic", year = 1996, fuelType = FuelType.PETROL,
                createdAt = now, updatedAt = now,
            ),
        )
        members.save(ProjectMemberEntity(projectId = project.id, userId = owner.id, role = ProjectRole.OWNER, joinedAt = now))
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

    private fun tokenOf(json: String): String = Regex("/invite/([A-Za-z0-9_-]+)\"").find(json)!!.groupValues[1]

    companion object {
        private const val PASSWORD = "Password123"

        private fun invitationsOf(projectId: UUID) = "/api/v1/projects/$projectId/invitations"

        private fun previewOf(token: String) = "/api/v1/invitations/$token"

        private fun acceptOf(token: String) = "/api/v1/invitations/$token/accept"
    }
}
