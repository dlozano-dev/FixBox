package com.fixbox.dev

import com.fixbox.project.FuelType
import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectMemberEntity
import com.fixbox.project.ProjectMemberRepository
import com.fixbox.project.ProjectRepository
import com.fixbox.project.ProjectRole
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
