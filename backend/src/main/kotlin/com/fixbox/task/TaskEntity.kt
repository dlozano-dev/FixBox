package com.fixbox.task

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/** A piece of work on a car (docs/database.md `tasks`). Only `TaskWorkflow` decides `status`. */
@Entity
@Table(name = "tasks")
class TaskEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "project_id", nullable = false, updatable = false)
    val projectId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var category: TaskCategory,

    @Column(nullable = false, length = 200)
    var title: String,

    @Column(columnDefinition = "TEXT")
    var description: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var priority: TaskPriority = TaskPriority.MEDIUM,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: TaskStatus,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int,

    @Column(name = "estimated_duration_minutes")
    var estimatedDurationMinutes: Int? = null,

    @Column(name = "scheduled_start_at")
    var scheduledStartAt: Instant? = null,

    @Column(name = "scheduled_duration_minutes")
    var scheduledDurationMinutes: Int? = null,

    @Column(name = "created_by", nullable = false, updatable = false)
    val createdBy: UUID,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
