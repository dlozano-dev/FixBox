package com.fixbox.expense

import com.fixbox.project.NOTES_MAX_LENGTH
import com.fixbox.user.UserRef
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * Create/update body (full object, docs/api.md §10). Strings are trimmed; blank notes become null.
 * `taskId` must be a task of the same car (D-58).
 */
data class ExpenseInput(
    @field:NotBlank @field:Size(max = 200)
    val description: String,
    @field:DecimalMin("0") @field:Digits(integer = 10, fraction = 2)
    val amount: BigDecimal,
    val expenseDate: LocalDate,
    @field:Size(max = NOTES_MAX_LENGTH)
    val notes: String? = null,
    val taskId: UUID? = null,
)

data class Expense(
    val id: UUID,
    val description: String,
    val amount: BigDecimal,
    val expenseDate: LocalDate,
    val notes: String?,
    val taskId: UUID?,
    val task: ExpenseTask?,
    val createdBy: UserRef,
    val createdAt: Instant,
)

/** The linked task, so a list row can show its title without another request. */
data class ExpenseTask(
    val id: UUID,
    val title: String,
)
