package com.fixbox.task

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/** A user participating in a task (docs/database.md `task_participants`). The car owner always is one. */
@Entity
@Table(name = "task_participants")
class TaskParticipantEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "task_id", nullable = false, updatable = false)
    val taskId: UUID,

    @Column(name = "user_id", nullable = false, updatable = false)
    val userId: UUID,

    @Column(name = "joined_at", nullable = false, updatable = false)
    val joinedAt: Instant,
)
