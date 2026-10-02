package com.fixbox.task

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.util.UUID

interface TaskItemRepository : JpaRepository<TaskItemEntity, UUID> {

    /** Parts first, then tools, each in their own order. */
    @Query("select i from TaskItemEntity i where i.taskId = :taskId order by i.type, i.sortOrder, i.createdAt")
    fun findForTask(taskId: UUID): List<TaskItemEntity>

    @Query("select max(i.sortOrder) from TaskItemEntity i where i.taskId = :taskId and i.type = :type")
    fun findMaxSortOrder(taskId: UUID, type: TaskItemType): Int?

    /** Item and available-item counts per task, for list rows. Tasks without items are left out. */
    @Query(
        """select new com.fixbox.task.ItemCounts(i.taskId, count(i), sum(case when i.available = true then 1L else 0L end))
           from TaskItemEntity i where i.taskId in :taskIds group by i.taskId""",
    )
    fun countByTask(taskIds: Collection<UUID>): List<ItemCounts>

    /** Σ quantity × unitPrice of priced PART items in the car's COMPLETED tasks (domain.md §12, D-64). Unrounded. */
    @Query(
        """select coalesce(sum(i.quantity * i.unitPrice), 0)
           from TaskItemEntity i, TaskEntity t
           where i.taskId = t.id and t.projectId = :projectId
             and t.status = com.fixbox.task.TaskStatus.COMPLETED
             and i.type = com.fixbox.task.TaskItemType.PART and i.unitPrice is not null""",
    )
    fun sumCompletedPartsCost(projectId: UUID): BigDecimal
}

data class ItemCounts(val taskId: UUID, val itemCount: Long, val availableItemCount: Long)
