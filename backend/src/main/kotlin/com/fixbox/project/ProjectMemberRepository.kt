package com.fixbox.project

import com.fixbox.user.UserEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface ProjectMemberRepository : JpaRepository<ProjectMemberEntity, UUID> {
    fun findByProjectIdAndUserId(projectId: UUID, userId: UUID): ProjectMemberEntity?

    fun countByProjectId(projectId: UUID): Long

    /** Members of the car with their user: owner first, then joining order (D-49). */
    @Query(
        """select new com.fixbox.project.MemberUser(m, u)
           from ProjectMemberEntity m, UserEntity u
           where u.id = m.userId and m.projectId = :projectId
           order by case m.role when com.fixbox.project.ProjectRole.OWNER then 0 else 1 end, m.joinedAt, u.username""",
    )
    fun findWithUsers(projectId: UUID): List<MemberUser>
}

data class MemberUser(val member: ProjectMemberEntity, val user: UserEntity)
