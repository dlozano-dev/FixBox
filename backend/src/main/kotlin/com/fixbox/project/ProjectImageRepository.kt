package com.fixbox.project

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ProjectImageRepository : JpaRepository<ProjectImageEntity, UUID> {
    fun findByProjectId(projectId: UUID): List<ProjectImageEntity>

    fun findByProjectIdAndSlot(projectId: UUID, slot: ImageSlot): ProjectImageEntity?

    fun findByProjectIdInAndSlot(projectIds: Collection<UUID>, slot: ImageSlot): List<ProjectImageEntity>
}
