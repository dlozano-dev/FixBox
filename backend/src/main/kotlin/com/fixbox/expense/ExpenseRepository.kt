package com.fixbox.expense

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.util.UUID

interface ExpenseRepository : JpaRepository<ExpenseEntity, UUID> {

    /** Newest first (docs/api.md §10); `id` only keeps pages stable when date and creation time tie. */
    @Query(
        value = "select e from ExpenseEntity e where e.projectId = :projectId order by e.expenseDate desc, e.createdAt desc, e.id",
        countQuery = "select count(e) from ExpenseEntity e where e.projectId = :projectId",
    )
    fun findForList(projectId: UUID, pageable: Pageable): Page<ExpenseEntity>

    @Query("select coalesce(sum(e.amount), 0) from ExpenseEntity e where e.projectId = :projectId")
    fun sumAmount(projectId: UUID): BigDecimal
}
