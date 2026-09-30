package com.fixbox.project

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/** A user's membership in a car (docs/database.md `project_members`). The owner has a row too. */
@Entity
@Table(name = "project_members")
class ProjectMemberEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "project_id", nullable = false, updatable = false)
    val projectId: UUID,

    @Column(name = "user_id", nullable = false, updatable = false)
    val userId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var role: ProjectRole,

    @Column(name = "joined_at", nullable = false, updatable = false)
    val joinedAt: Instant,
)
