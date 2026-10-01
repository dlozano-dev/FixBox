package com.fixbox.task

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** A PART or TOOL a task needs (docs/database.md `task_items`). */
@Entity
@Table(name = "task_items")
class TaskItemEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "task_id", nullable = false, updatable = false)
    val taskId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var type: TaskItemType,

    @Column(nullable = false, length = 200)
    var name: String,

    @Column(nullable = false, precision = 10, scale = 2)
    var quantity: BigDecimal = BigDecimal.ONE,

    @Column(name = "unit_price", precision = 12, scale = 2)
    var unitPrice: BigDecimal? = null,

    @Column(length = 2048)
    var url: String? = null,

    @Column(columnDefinition = "TEXT")
    var notes: String? = null,

    @Column(nullable = false)
    var available: Boolean = false,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
