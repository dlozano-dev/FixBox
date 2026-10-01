package com.fixbox.expense

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.web.PageResponse
import com.fixbox.common.web.toPageResponse
import com.fixbox.project.ProjectAccess
import com.fixbox.project.ProjectRole
import com.fixbox.storage.ImageService
import com.fixbox.task.TaskEntity
import com.fixbox.task.TaskRepository
import com.fixbox.user.UserRepository
import com.fixbox.user.toUserRef
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** Expenses of a car: members read, the owner writes (domain.md §12 §13, api.md §10). */
@Service
class ExpenseService(
    private val expenses: ExpenseRepository,
    private val tasks: TaskRepository,
    private val users: UserRepository,
    private val access: ProjectAccess,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun list(userId: UUID, projectId: UUID, page: Int, size: Int): PageResponse<Expense> {
        access.requireMember(projectId, userId)
        val result = expenses.findForList(projectId, PageRequest.of(page, size))
        if (result.isEmpty) return result.toPageResponse(emptyList())

        val linked = tasks.findAllById(result.content.mapNotNull { it.taskId }.toSet()).associateBy { it.id }
        val creators = users.findAllById(result.content.map { it.createdBy }.toSet()).associate { it.id to it.toUserRef(images) }
        return result.toPageResponse(
            result.content.map { it.toDto(it.taskId?.let(linked::get), creators.getValue(it.createdBy)) },
        )
    }

    @Transactional
    fun create(userId: UUID, projectId: UUID, input: ExpenseInput): Expense {
        access.requireOwner(projectId, userId)
        val task = linkedTask(projectId, input.taskId)
        val now = Instant.now(clock)
        val expense = ExpenseEntity(
            projectId = projectId,
            description = "",
            amount = input.amount,
            expenseDate = input.expenseDate,
            createdBy = userId,
            createdAt = now,
            updatedAt = now,
        ).apply { updateFrom(input) }
        expenses.save(expense)
        return dto(expense, task)
    }

    @Transactional
    fun update(userId: UUID, expenseId: UUID, input: ExpenseInput): Expense {
        val expense = loadForOwner(expenseId, userId)
        val task = linkedTask(expense.projectId, input.taskId)
        expense.updateFrom(input)
        expense.updatedAt = Instant.now(clock)
        return dto(expense, task)
    }

    @Transactional
    fun delete(userId: UUID, expenseId: UUID) {
        expenses.delete(loadForOwner(expenseId, userId))
    }

    /** Non-members get EXPENSE_NOT_FOUND, like for a missing expense; members get PROJECT_OWNER_REQUIRED (D-58). */
    private fun loadForOwner(expenseId: UUID, userId: UUID): ExpenseEntity {
        val expense = expenses.findById(expenseId).orElse(null)
        val membership = expense?.let { access.findMember(it.projectId, userId) }
            ?: throw ApiException(ErrorCode.EXPENSE_NOT_FOUND)
        if (membership.role != ProjectRole.OWNER) throw ApiException(ErrorCode.PROJECT_OWNER_REQUIRED)
        return expense
    }

    /** A missing task or one of another car is a validation error on `taskId` (D-58). */
    private fun linkedTask(projectId: UUID, taskId: UUID?): TaskEntity? {
        if (taskId == null) return null
        return tasks.findById(taskId).orElse(null)?.takeIf { it.projectId == projectId }
            ?: throw ApiException(ErrorCode.VALIDATION_ERROR, details = mapOf("taskId" to "must be a task of this car"))
    }

    private fun dto(expense: ExpenseEntity, task: TaskEntity?): Expense {
        val creator = users.findById(expense.createdBy).orElseThrow { IllegalStateException("Creator of ${expense.id} missing") }
        return expense.toDto(task, creator.toUserRef(images))
    }
}
