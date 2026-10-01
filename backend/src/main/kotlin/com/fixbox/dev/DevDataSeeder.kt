package com.fixbox.dev

import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.task.TaskCategory
import com.fixbox.task.TaskEntity
import com.fixbox.task.TaskParticipantEntity
import com.fixbox.task.TaskParticipantRepository
import com.fixbox.task.TaskPriority
import com.fixbox.task.TaskRepository
import com.fixbox.task.TaskWorkflow
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

/**
 * Demo data for local development (docs/database.md §5). Runs only when `users` is empty.
 * Later tasks extend it with tasks, items, schedules and expenses.
 */
@Component
@Profile("local")
class DevDataSeeder(
    private val users: UserRepository,
    private val projects: ProjectRepository,
    private val members: ProjectMemberRepository,
    private val tasks: TaskRepository,
    private val participants: TaskParticipantRepository,
    private val passwordEncoder: PasswordEncoder,
    private val clock: Clock,
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun run(args: ApplicationArguments) {
        seed()
    }

    /** Returns false when there is already data. */
    @Transactional
    fun seed(): Boolean {
        if (users.count() > 0) return false
        val now = Instant.now(clock)

        val demo = user("demo", now)
        val friend = user("friend", now)

        // The Civic is created first so the E280 comes first on the dashboard (newest first).
        val civic = car(
            ProjectEntity(
                ownerId = demo.id,
                brand = "Honda",
                model = "Civic",
                chassis = "EJ9",
                year = 1996,
                powerHp = 75,
                displacementCc = 1396,
                fuelType = FuelType.PETROL,
                createdAt = now.minusSeconds(1),
                updatedAt = now.minusSeconds(1),
            ),
        )
        val e280 = car(
            ProjectEntity(
                ownerId = demo.id,
                brand = "Mercedes-Benz",
                model = "E280",
                chassis = "W210",
                year = 1998,
                powerHp = 204,
                displacementCc = 2799,
                fuelType = FuelType.PETROL,
                bodyType = "Sedan",
                createdAt = now,
                updatedAt = now,
            ),
        )
        members.save(ProjectMemberEntity(projectId = civic.id, userId = friend.id, role = ProjectRole.MEMBER, joinedAt = now))

        // TODO(FIX-031/FIX-040): items, every status and schedules this week. For now all tasks are READY (no items).
        task(e280, TaskCategory.EXTERIOR, "Fix rust on the rear wheel arches", demo, now, TaskPriority.HIGH)
        task(e280, TaskCategory.EXTERIOR, "Polish the headlights", demo, now, TaskPriority.LOW)
        task(e280, TaskCategory.INTERIOR, "Repair the driver seat bolster", demo, now)
        task(e280, TaskCategory.ENGINE, "Replace the spark plugs", demo, now, estimatedDurationMinutes = 90)
        task(civic, TaskCategory.ENGINE, "Change the timing belt", friend, now, TaskPriority.HIGH, 240)
        task(civic, TaskCategory.INTERIOR, "Replace the gear knob", demo, now, TaskPriority.LOW)

        log.info("Seeded demo data: users {}, {}; cars {}, {}", demo.username, friend.username, e280.model, civic.model)
        return true
    }

    private fun user(username: String, now: Instant): UserEntity =
        users.save(
            UserEntity(
                username = username,
                email = "$username@fixbox.local",
                passwordHash = passwordEncoder.encode(PASSWORD)!!,
                emailVerified = true,
                createdAt = now,
                updatedAt = now,
            ),
        )

    /** Appended to its category; the owner and a MEMBER creator are participants (domain.md §11). */
    private fun task(
        project: ProjectEntity,
        category: TaskCategory,
        title: String,
        createdBy: UserEntity,
        now: Instant,
        priority: TaskPriority = TaskPriority.MEDIUM,
        estimatedDurationMinutes: Int? = null,
    ): TaskEntity {
        val task = tasks.save(
            TaskEntity(
                projectId = project.id,
                category = category,
                title = title,
                priority = priority,
                status = TaskWorkflow.initialStatus(),
                sortOrder = (tasks.findMaxSortOrder(project.id, category) ?: -1) + 1,
                estimatedDurationMinutes = estimatedDurationMinutes,
                createdBy = createdBy.id,
                createdAt = now,
                updatedAt = now,
            ),
        )
        (setOf(project.ownerId) + createdBy.id).forEach {
            participants.save(TaskParticipantEntity(taskId = task.id, userId = it, joinedAt = now))
        }
        return task
    }

    private fun car(project: ProjectEntity): ProjectEntity {
        projects.save(project)
        members.save(
            ProjectMemberEntity(projectId = project.id, userId = project.ownerId, role = ProjectRole.OWNER, joinedAt = project.createdAt),
        )
        return project
    }

    private companion object {
        const val PASSWORD = "Password123"
    }
}
