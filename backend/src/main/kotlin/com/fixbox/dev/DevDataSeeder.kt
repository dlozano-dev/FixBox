package com.fixbox.dev

import com.fixbox.common.security.SecureTokens
import com.fixbox.expense.ExpenseEntity
import com.fixbox.expense.ExpenseRepository
import com.fixbox.invitation.ProjectInvitationEntity
import com.fixbox.invitation.ProjectInvitationRepository
import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
import com.fixbox.task.TaskCategory
import com.fixbox.task.TaskEntity
import com.fixbox.task.TaskItemEntity
import com.fixbox.task.TaskItemRepository
import com.fixbox.task.TaskItemType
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
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Demo data for local development (docs/database.md §5). Runs only when `users` is empty.
 */
@Component
@Profile("local")
class DevDataSeeder(
    private val users: UserRepository,
    private val projects: ProjectRepository,
    private val members: ProjectMemberRepository,
    private val tasks: TaskRepository,
    private val items: TaskItemRepository,
    private val participants: TaskParticipantRepository,
    private val expenses: ExpenseRepository,
    private val invitations: ProjectInvitationRepository,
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

        // Schedules this week go through TaskWorkflow, like the workflow endpoints (domain.md §9 §10).
        val today = now.truncatedTo(ChronoUnit.DAYS)
        val rust = task(e280, TaskCategory.EXTERIOR, "Fix rust on the rear wheel arches", demo, now, TaskPriority.HIGH).withItems(
            now,
            Item(TaskItemType.PART, "Rust converter", available = true, unitPrice = "14.95"),
            Item(TaskItemType.PART, "Body filler", available = false, unitPrice = "12.50"),
            Item(TaskItemType.TOOL, "Angle grinder", available = true),
        )
        task(e280, TaskCategory.EXTERIOR, "Polish the headlights", demo, now, TaskPriority.LOW).withItems(
            now,
            Item(TaskItemType.PART, "Headlight restoration kit", available = true, unitPrice = "24.99"),
        ).scheduled(today.plus(1, ChronoUnit.DAYS).plus(16, ChronoUnit.HOURS), 60)
        task(e280, TaskCategory.INTERIOR, "Repair the driver seat bolster", demo, now)
        task(e280, TaskCategory.ENGINE, "Replace the spark plugs", demo, now, estimatedDurationMinutes = 90).withItems(
            now,
            Item(TaskItemType.PART, "Spark plug", available = true, quantity = "6", unitPrice = "8.25"),
            Item(TaskItemType.TOOL, "Spark plug socket 16 mm", available = true),
        ).scheduled(today.plus(3, ChronoUnit.DAYS).plus(9, ChronoUnit.HOURS), 90)
        val oil = task(e280, TaskCategory.ENGINE, "Change the engine oil", demo, now, estimatedDurationMinutes = 60).withItems(
            now,
            Item(TaskItemType.PART, "Engine oil 5W-40 (litre)", available = true, quantity = "8", unitPrice = "7.90"),
            Item(TaskItemType.PART, "Oil filter", available = true, unitPrice = "11.40"),
        ).also {
            TaskWorkflow.start(it)
            TaskWorkflow.complete(it)
            tasks.save(it)
        }
        val timingBelt = task(civic, TaskCategory.ENGINE, "Change the timing belt", friend, now, TaskPriority.HIGH, 240).withItems(
            now,
            Item(TaskItemType.PART, "Timing belt kit", available = true, unitPrice = "89.90"),
            Item(TaskItemType.PART, "Water pump", available = false, unitPrice = "45.00"),
            Item(TaskItemType.TOOL, "Torque wrench", available = true),
        )
        task(civic, TaskCategory.INTERIOR, "Replace the gear knob", demo, now, TaskPriority.LOW)
            .scheduled(today.plus(10, ChronoUnit.HOURS), 30)
            .also {
                TaskWorkflow.start(it)
                tasks.save(it)
            }

        // Expenses are owner-only, so demo pays for everything (domain.md §13).
        val date = LocalDate.now(clock)
        expense(e280, demo, now, "Rust converter and body filler", "27.45", date.minusDays(12), rust)
        expense(e280, demo, now, "Engine oil and filter", "74.60", date.minusDays(5), oil)
        expense(e280, demo, now, "Technical inspection (ITV)", "45.10", date.minusDays(30))
        expense(civic, demo, now, "Timing belt kit", "89.90", date.minusDays(2), timingBelt)

        // An active link on the E280 so the owner's invitation list isn't empty. Its raw token is thrown away
        // (only the hash is stored, domain.md §6): to try accepting, create a new link from the app.
        invitations.save(
            ProjectInvitationEntity(
                projectId = e280.id,
                createdBy = demo.id,
                tokenHash = SecureTokens.hash(SecureTokens.generate()),
                expiresAt = now.plus(ProjectInvitationEntity.LIFETIME),
                createdAt = now,
            ),
        )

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

    /** Adds the items in order and recalculates the status, like the item endpoints do (domain.md §9). */
    private fun TaskEntity.withItems(now: Instant, vararg list: Item): TaskEntity {
        val sortOrders = mutableMapOf<TaskItemType, Int>()
        for (item in list) {
            items.save(
                TaskItemEntity(
                    taskId = id,
                    type = item.type,
                    name = item.name,
                    quantity = BigDecimal(item.quantity),
                    unitPrice = item.unitPrice?.let(::BigDecimal),
                    available = item.available,
                    sortOrder = sortOrders.merge(item.type, 0) { old, _ -> old + 1 }!!,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        TaskWorkflow.recalculate(this, list.map { it.available })
        return tasks.save(this)
    }

    private fun TaskEntity.scheduled(startAt: Instant, durationMinutes: Int): TaskEntity {
        TaskWorkflow.schedule(this, startAt, durationMinutes)
        return tasks.save(this)
    }

    private fun expense(
        project: ProjectEntity,
        createdBy: UserEntity,
        now: Instant,
        description: String,
        amount: String,
        expenseDate: LocalDate,
        task: TaskEntity? = null,
    ) {
        expenses.save(
            ExpenseEntity(
                projectId = project.id,
                taskId = task?.id,
                description = description,
                amount = BigDecimal(amount),
                expenseDate = expenseDate,
                createdBy = createdBy.id,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private class Item(
        val type: TaskItemType,
        val name: String,
        val available: Boolean,
        val quantity: String = "1",
        val unitPrice: String? = null,
    )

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
