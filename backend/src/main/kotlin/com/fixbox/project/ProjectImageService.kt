package com.fixbox.project

import com.fixbox.common.error.ApiException
import com.fixbox.common.error.ErrorCode
import com.fixbox.common.web.ImageUrls
import com.fixbox.storage.ImageConfirm
import com.fixbox.storage.ImageService
import com.fixbox.storage.UploadTarget
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.util.UUID

/** The 4 image slots of a car (domain.md §5, api.md §6 Images, D-53). Owner only. */
@Service
class ProjectImageService(
    private val projects: ProjectRepository,
    private val projectImages: ProjectImageRepository,
    private val access: ProjectAccess,
    private val images: ImageService,
    private val clock: Clock,
) {

    @Transactional(readOnly = true)
    fun uploadTarget(userId: UUID, projectId: UUID, slot: ImageSlot): UploadTarget {
        access.requireOwner(projectId, userId)
        return images.uploadTarget(keyPrefix(projectId, slot))
    }

    /** Stores the uploaded pair in the slot; a replaced pair is deleted from storage after commit. */
    @Transactional
    fun confirm(userId: UUID, projectId: UUID, slot: ImageSlot, confirm: ImageConfirm): ImageUrls {
        access.requireOwner(projectId, userId)
        val current = projectImages.findByProjectIdAndSlot(projectId, slot)
        if (current?.storageKey == confirm.storageKey && current.thumbKey == confirm.thumbStorageKey) {
            return images.urls(current.storageKey, current.thumbKey)
        }
        val sizeBytes = images.verify(keyPrefix(projectId, slot), confirm).toInt()
        val now = Instant.now(clock)
        if (current == null) {
            projectImages.save(
                ProjectImageEntity(
                    projectId = projectId,
                    slot = slot,
                    storageKey = confirm.storageKey,
                    thumbKey = confirm.thumbStorageKey,
                    width = confirm.width,
                    height = confirm.height,
                    sizeBytes = sizeBytes,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        } else {
            images.deleteAfterCommit(listOf(current.storageKey, current.thumbKey))
            current.storageKey = confirm.storageKey
            current.thumbKey = confirm.thumbStorageKey
            current.width = confirm.width
            current.height = confirm.height
            current.sizeBytes = sizeBytes
            current.updatedAt = now
        }
        touch(projectId, now)
        return images.urls(confirm.storageKey, confirm.thumbStorageKey)
    }

    /** Idempotent: an empty slot is a no-op. */
    @Transactional
    fun delete(userId: UUID, projectId: UUID, slot: ImageSlot) {
        access.requireOwner(projectId, userId)
        val current = projectImages.findByProjectIdAndSlot(projectId, slot) ?: return
        projectImages.delete(current)
        images.deleteAfterCommit(listOf(current.storageKey, current.thumbKey))
        touch(projectId, Instant.now(clock))
    }

    private fun touch(projectId: UUID, now: Instant) {
        projects.findById(projectId).orElseThrow { ApiException(ErrorCode.PROJECT_NOT_FOUND) }.updatedAt = now
    }

    private fun keyPrefix(projectId: UUID, slot: ImageSlot) = "projects/$projectId/$slot"
}
