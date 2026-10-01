package com.fixbox.dev

import com.fixbox.expense.ExpenseRepository
import com.fixbox.invitation.ProjectInvitationRepository
import com.fixbox.project.FuelType
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.support.Browser
import com.fixbox.task.TaskCategory
import com.fixbox.task.TaskItemRepository
import com.fixbox.task.TaskParticipantRepository
import com.fixbox.task.TaskRepository
import com.fixbox.task.TaskStatus
import com.fixbox.support.IntegrationTest
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Demo data from docs/database.md §5. The seeder is a `local` bean, so the test builds it by hand. */
class DevDataSeederTest : IntegrationTest() {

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
    private lateinit var expenses: ExpenseRepository

    @Autowired
    private lateinit var invitations: ProjectInvitationRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var clock: Clock

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val seeder by lazy { DevDataSeeder(users, projects, members, tasks, items, participants, expenses, invitations, passwordEncoder, clock) }

    @BeforeEach
    @AfterEach
    fun cleanUp() {
        jdbc.update("DELETE FROM SPRING_SESSION")
        projects.deleteAll()
        users.deleteAll()
    }

    @Test
    fun `seeds both demo users and cars into an empty database`() {
        assertTrue(seeder.seed())

        val demo = users.findByEmail("demo@fixbox.local")!!
        val friend = users.findByEmail("friend@fixbox.local")!!
        assertEquals("demo", demo.username)
        assertEquals("friend", friend.username)
        assertTrue(demo.emailVerified && friend.emailVerified)

        val (e280, civic) = projects.findAllForUser(demo.id).map { it.project }
        assertEquals(
            listOf("Mercedes-Benz", "E280", "W210", 1998, 204, 2799, FuelType.PETROL, "Sedan"),
            listOf(e280.brand, e280.model, e280.chassis, e280.year, e280.powerHp, e280.displacementCc, e280.fuelType, e280.bodyType),
        )
        assertEquals(
            listOf("Honda", "Civic", "EJ9", 1996, 75, 1396, FuelType.PETROL),
            listOf(civic.brand, civic.model, civic.chassis, civic.year, civic.powerHp, civic.displacementCc, civic.fuelType),
        )
        assertEquals(ProjectRole.OWNER, members.findByProjectIdAndUserId(e280.id, demo.id)?.role)
        assertEquals(ProjectRole.OWNER, members.findByProjectIdAndUserId(civic.id, demo.id)?.role)

        assertEquals(listOf(civic.id to ProjectRole.MEMBER), projects.findAllForUser(friend.id).map { it.project.id to it.role })

        val all = tasks.findAll()
        assertEquals(setOf(e280.id, civic.id), all.map { it.projectId }.toSet())
        assertEquals(TaskCategory.entries.toSet(), all.filter { it.projectId == e280.id }.map { it.category }.toSet())
        assertEquals(
            setOf("Fix rust on the rear wheel arches", "Change the timing belt"),
            all.filter { it.status == TaskStatus.TODO }.map { it.title }.toSet(),
            "tasks with a missing item are TODO",
        )
        assertEquals(TaskStatus.entries.toSet(), all.map { it.status }.toSet(), "every status is covered")
        assertEquals(
            setOf("Polish the headlights", "Replace the spark plugs", "Replace the gear knob"),
            all.filter { it.scheduledStartAt != null }.map { it.title }.toSet(),
            "a few schedules this week",
        )
        assertEquals(TaskStatus.IN_PROGRESS, all.single { it.title == "Replace the gear knob" }.status)
        assertEquals(11, items.count())
        val owned = participants.findWithUsers(all.map { it.id }).groupBy({ it.taskId }, { it.user.id })
        assertTrue(all.all { demo.id in owned[it.id].orEmpty() }, "the owner participates in every task")
        val timingBelt = all.single { it.createdBy == friend.id }
        assertEquals(setOf(demo.id, friend.id), owned[timingBelt.id]?.toSet())

        val seeded = expenses.findAll()
        assertEquals(4, seeded.size)
        assertTrue(seeded.all { it.createdBy == demo.id }, "expenses are owner-only")
        assertEquals(timingBelt.id, seeded.single { it.projectId == civic.id }.taskId)
        assertEquals(BigDecimal("147.15"), expenses.sumAmount(e280.id))

        assertEquals(1, invitations.findActive(e280.id, Instant.now(clock)).size, "an active invitation link")
        assertTrue(invitations.findActive(civic.id, Instant.now(clock)).isEmpty())
    }

    @Test
    fun `demo users can log in with the documented password`() {
        seeder.seed()

        for (email in listOf("demo@fixbox.local", "friend@fixbox.local")) {
            Browser(mockMvc).apply {
                fetchCsrfToken()
                login(email, "Password123").andExpect { status { isOk() } }
            }
        }
    }

    @Test
    fun `does nothing when there are users already`() {
        val now = Instant.now()
        users.save(UserEntity(username = "david", email = "david@fixbox.local", passwordHash = "x", createdAt = now, updatedAt = now))

        assertFalse(seeder.seed())

        assertEquals(1, users.count())
        assertEquals(0, projects.count())
    }
}
