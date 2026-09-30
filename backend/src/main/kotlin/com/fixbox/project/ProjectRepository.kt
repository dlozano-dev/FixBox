package com.fixbox.project

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface ProjectRepository : JpaRepository<ProjectEntity, UUID> {

    /** Every car the user owns or joined, with the user's role, newest car first. */
    @Query(
        """select new com.fixbox.project.ProjectWithRole(p, m.role)
           from ProjectEntity p, ProjectMemberEntity m
           where m.projectId = p.id and m.userId = :userId
           order by p.createdAt desc""",
    )
    fun findAllForUser(userId: UUID): List<ProjectWithRole>
}

data class ProjectWithRole(val project: ProjectEntity, val role: ProjectRole)
