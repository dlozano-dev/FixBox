package com.fixbox.expense

import com.fixbox.task.TaskEntity
import com.fixbox.user.UserRef
import java.math.RoundingMode

fun ExpenseEntity.toDto(task: TaskEntity?, createdBy: UserRef) = Expense(
    id = id,
    description = description,
    amount = amount.setScale(2, RoundingMode.UNNECESSARY),
    expenseDate = expenseDate,
    notes = notes,
    taskId = task?.id,
    task = task?.let { ExpenseTask(id = it.id, title = it.title) },
    createdBy = createdBy,
    createdAt = createdAt,
)

/** Copies the (already validated) input onto the entity, trimming strings and turning blank notes into null. */
fun ExpenseEntity.updateFrom(input: ExpenseInput) {
    description = input.description.trim()
    amount = input.amount.setScale(2, RoundingMode.UNNECESSARY)
    expenseDate = input.expenseDate
    notes = input.notes?.trim()?.ifEmpty { null }
    taskId = input.taskId
}
