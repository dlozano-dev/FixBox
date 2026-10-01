package com.fixbox.expense

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Money spent on a car, in EUR (docs/database.md `expenses`). */
@Entity
@Table(name = "expenses")
class ExpenseEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "project_id", nullable = false, updatable = false)
    val projectId: UUID,

    /** Optional link to a task of the same car; set to null by the database when the task is deleted. */
    @Column(name = "task_id")
    var taskId: UUID? = null,

    @Column(nullable = false, length = 200)
    var description: String,

    @Column(nullable = false, precision = 12, scale = 2)
    var amount: BigDecimal,

    @Column(name = "expense_date", nullable = false)
    var expenseDate: LocalDate,

    @Column(columnDefinition = "TEXT")
    var notes: String? = null,

    @Column(name = "created_by", nullable = false, updatable = false)
    val createdBy: UUID,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
