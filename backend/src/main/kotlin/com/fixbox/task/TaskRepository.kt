package com.fixbox.task

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import com.fixbox.project.ProjectEntity
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.UUID

interface TaskRepository : JpaRepository<TaskEntity, UUID> {

    /** Ordered by category (enum order, like the UI tabs), then `sortOrder`. [category] null = all categories. */
    @Query(
        value = """select t from TaskEntity t
                   where t.projectId = :projectId and t.status in :statuses
                     and (:category is null or t.category = :category)
                   order by case t.category
                              when com.fixbox.task.TaskCategory.EXTERIOR then 0
                              when com.fixbox.task.TaskCategory.INTERIOR then 1
                              else 2 end,
                            t.sortOrder, t.createdAt""",
        countQuery = """select count(t) from TaskEntity t
                        where t.projectId = :projectId and t.status in :statuses
                          and (:category is null or t.category = :category)""",
    )
    fun findForList(
        projectId: UUID,
        category: TaskCategory?,
        statuses: Collection<TaskStatus>,
        pageable: Pageable,
    ): Page<TaskEntity>

    /** For the "only COMPLETED" filter: most recently changed first. */
    @Query(
        value = """select t from TaskEntity t
                   where t.projectId = :projectId and t.status in :statuses
                     and (:category is null or t.category = :category)
                   order by t.updatedAt desc, t.id""",
        countQuery = """select count(t) from TaskEntity t
                        where t.projectId = :projectId and t.status in :statuses
                          and (:category is null or t.category = :category)""",
    )
    fun findForListByUpdatedAt(
        projectId: UUID,
        category: TaskCategory?,
        statuses: Collection<TaskStatus>,
        pageable: Pageable,
    ): Page<TaskEntity>

    fun findByProjectIdAndCategoryAndStatusNot(projectId: UUID, category: TaskCategory, status: TaskStatus): List<TaskEntity>

    @Query("select max(t.sortOrder) from TaskEntity t where t.projectId = :projectId and t.category = :category")
    fun findMaxSortOrder(projectId: UUID, category: TaskCategory): Int?

    @Query(
        """select new com.fixbox.task.StatusCount(t.status, count(t))
           from TaskEntity t where t.projectId = :projectId group by t.status""",
    )
    fun countByStatus(projectId: UUID): List<StatusCount>

    @Query(
        """select new com.fixbox.task.ProjectTaskCount(t.projectId, count(t))
           from TaskEntity t
           where t.projectId in :projectIds and t.status <> com.fixbox.task.TaskStatus.COMPLETED
           group by t.projectId""",
    )
    fun countOpenByProject(projectIds: Collection<UUID>): List<ProjectTaskCount>

    /** Calendar: tasks with a schedule starting in `[from, to)` on the user's cars ([projectId] null = all), earliest first. */
    @Query(
        """select new com.fixbox.task.ScheduledTask(t, p)
           from TaskEntity t, ProjectEntity p, ProjectMemberEntity m
           where t.projectId = p.id and m.projectId = p.id and m.userId = :userId
             and (:projectId is null or p.id = :projectId)
             and t.scheduledStartAt >= :from and t.scheduledStartAt < :to
           order by t.scheduledStartAt, t.id""",
    )
    fun findScheduledForUser(userId: UUID, projectId: UUID?, from: Instant, to: Instant): List<ScheduledTask>
}

data class ScheduledTask(val task: TaskEntity, val project: ProjectEntity)

data class StatusCount(val status: TaskStatus, val count: Long)

data class ProjectTaskCount(val projectId: UUID, val count: Long)
