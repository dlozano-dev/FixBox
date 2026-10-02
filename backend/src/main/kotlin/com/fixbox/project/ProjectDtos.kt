package com.fixbox.project

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fixbox.common.web.ImageUrls
import com.fixbox.user.UserRef
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** Create/update body (full object, docs/api.md §6). Strings are trimmed; blank optional strings become null. */
data class ProjectInput(
    @field:NotBlank @field:Size(max = 60)
    val brand: String,
    @field:NotBlank @field:Size(max = 60)
    val model: String,
    @field:Size(max = 60)
    val version: String? = null,
    @field:CarYear
    val year: Int,
    @field:PositiveOrZero
    val powerHp: Int? = null,
    @field:PositiveOrZero
    val displacementCc: Int? = null,
    val fuelType: FuelType,
    @field:Size(max = 60)
    val chassis: String? = null,
    @field:Size(max = 40)
    val bodyType: String? = null,
    @field:PositiveOrZero
    val mileageKm: Int? = null,
    @field:Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "must be a #RRGGBB color")
    val colorHex: String? = null,
    @field:DecimalMin("0") @field:Digits(integer = 10, fraction = 2)
    val initialCost: BigDecimal? = null,
    @field:Size(max = NOTES_MAX_LENGTH)
    val notes: String? = null,
)

/** D-38: `notes` is TEXT in the database; the API caps it. */
const val NOTES_MAX_LENGTH = 5000

data class ProjectSummary(
    val id: UUID,
    val brand: String,
    val model: String,
    val version: String?,
    val year: Int,
    val colorHex: String?,
    val myRole: ProjectRole,
    /** Null until a MAIN image is uploaded. */
    val mainImage: ImageUrls?,
    /** Tasks that are not COMPLETED. */
    val openTaskCount: Long,
)

data class ProjectDetail(
    val id: UUID,
    val brand: String,
    val model: String,
    val version: String?,
    val year: Int,
    val powerHp: Int?,
    val displacementCc: Int?,
    val fuelType: FuelType,
    val chassis: String?,
    val bodyType: String?,
    val mileageKm: Int?,
    val colorHex: String?,
    val initialCost: BigDecimal?,
    val notes: String?,
    val myRole: ProjectRole,
    val owner: UserRef,
    val images: ProjectImages,
    val memberCount: Long,
    val taskCounts: TaskCounts,
    val costSummary: CostSummary,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** One entry per uploaded image slot; missing slots are left out. */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectImages(
    @get:JsonProperty("MAIN") val main: ImageUrls? = null,
    @get:JsonProperty("EXTERIOR") val exterior: ImageUrls? = null,
    @get:JsonProperty("INTERIOR") val interior: ImageUrls? = null,
    @get:JsonProperty("ENGINE") val engine: ImageUrls? = null,
)

/** Number of tasks per status. */
data class TaskCounts(
    @get:JsonProperty("TODO") val todo: Long,
    @get:JsonProperty("READY") val ready: Long,
    @get:JsonProperty("SCHEDULED") val scheduled: Long,
    @get:JsonProperty("IN_PROGRESS") val inProgress: Long,
    @get:JsonProperty("COMPLETED") val completed: Long,
)

/** EUR with 2 decimals; totalInvested = initialCost + partsTotal + expensesTotal (domain.md §12, D-64). */
data class CostSummary(
    val initialCost: BigDecimal,
    /** Σ quantity × unitPrice of PART items in COMPLETED tasks; tools never count. */
    val partsTotal: BigDecimal,
    val expensesTotal: BigDecimal,
    val totalInvested: BigDecimal,
)
