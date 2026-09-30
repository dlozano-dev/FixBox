package com.fixbox.project

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ProjectMemberRepository : JpaRepository<ProjectMemberEntity, UUID> {
    fun findByProjectIdAndUserId(projectId: UUID, userId: UUID): ProjectMemberEntity?

    fun countByProjectId(projectId: UUID): Long
}
