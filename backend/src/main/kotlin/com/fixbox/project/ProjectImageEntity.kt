package com.fixbox.project

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/** The image of one slot of a car (docs/database.md `project_images`); width, height and size are the full image's. */
@Entity
@Table(name = "project_images")
class ProjectImageEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "project_id", nullable = false, updatable = false)
    val projectId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    val slot: ImageSlot,

    @Column(name = "storage_key", nullable = false, length = 300)
    var storageKey: String,

    @Column(name = "thumb_key", nullable = false, length = 300)
    var thumbKey: String,

    @Column(nullable = false)
    var width: Int,

    @Column(nullable = false)
    var height: Int,

    @Column(name = "size_bytes", nullable = false)
    var sizeBytes: Int,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
