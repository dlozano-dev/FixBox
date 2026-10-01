package com.fixbox.task

import com.fixbox.user.UserEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface TaskParticipantRepository : JpaRepository<TaskParticipantEntity, UUID> {

    /** Participants of the given tasks with their user, in joining order. */
    @Query(
        """select new com.fixbox.task.ParticipantUser(p.taskId, u)
           from TaskParticipantEntity p, UserEntity u
           where u.id = p.userId and p.taskId in :taskIds
           order by p.joinedAt, u.username""",
    )
    fun findWithUsers(taskIds: Collection<UUID>): List<ParticipantUser>

    fun existsByTaskIdAndUserId(taskId: UUID, userId: UUID): Boolean

    fun deleteByTaskIdAndUserId(taskId: UUID, userId: UUID): Long

    /** Every participation of the user in the project's tasks, completed ones included (domain.md §6). */
    @Modifying
    @Query(
        """delete from TaskParticipantEntity p
           where p.userId = :userId
             and p.taskId in (select t.id from TaskEntity t where t.projectId = :projectId)""",
    )
    fun deleteByProjectAndUser(projectId: UUID, userId: UUID): Int
}

data class ParticipantUser(val taskId: UUID, val user: UserEntity)
