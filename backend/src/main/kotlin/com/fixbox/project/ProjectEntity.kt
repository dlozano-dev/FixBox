package com.fixbox.project

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** A car (docs/database.md `projects`). */
@Entity
@Table(name = "projects")
class ProjectEntity(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "owner_id", nullable = false, updatable = false)
    val ownerId: UUID,

    @Column(nullable = false, length = 60)
    var brand: String,

    @Column(nullable = false, length = 60)
    var model: String,

    @Column(length = 60)
    var version: String? = null,

    @Column(nullable = false, columnDefinition = "SMALLINT")
    var year: Int,

    @Column(name = "power_hp")
    var powerHp: Int? = null,

    @Column(name = "displacement_cc")
    var displacementCc: Int? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 20)
    var fuelType: FuelType,

    @Column(length = 60)
    var chassis: String? = null,

    @Column(name = "body_type", length = 40)
    var bodyType: String? = null,

    @Column(name = "mileage_km")
    var mileageKm: Int? = null,

    @Column(name = "color_hex", columnDefinition = "CHAR(7)")
    var colorHex: String? = null,

    @Column(name = "initial_cost", precision = 12, scale = 2)
    var initialCost: BigDecimal? = null,

    @Column(columnDefinition = "TEXT")
    var notes: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
