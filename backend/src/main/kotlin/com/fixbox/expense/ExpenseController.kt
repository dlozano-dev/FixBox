package com.fixbox.expense

import com.fixbox.common.security.userId
import com.fixbox.common.web.PageResponse
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/** Expenses (docs/api.md §10). */
@RestController
@RequestMapping("/api/v1")
class ExpenseController(private val expenseService: ExpenseService) {

    @GetMapping("/projects/{projectId}/expenses")
    fun list(
        @PathVariable projectId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) size: Int,
        authentication: Authentication,
    ): PageResponse<Expense> = expenseService.list(authentication.userId(), projectId, page, size)

    @PostMapping("/projects/{projectId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @PathVariable projectId: UUID,
        @Valid @RequestBody body: ExpenseInput,
        authentication: Authentication,
    ): Expense = expenseService.create(authentication.userId(), projectId, body)

    @PutMapping("/expenses/{expenseId}")
    fun update(
        @PathVariable expenseId: UUID,
        @Valid @RequestBody body: ExpenseInput,
        authentication: Authentication,
    ): Expense = expenseService.update(authentication.userId(), expenseId, body)

    @DeleteMapping("/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable expenseId: UUID, authentication: Authentication) =
        expenseService.delete(authentication.userId(), expenseId)
}
