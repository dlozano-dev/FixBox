package com.fixbox.project

import com.fixbox.user.UserEntity
import com.fixbox.user.toUserRef
import java.math.BigDecimal
import java.math.RoundingMode

// TODO(FIX-060): presign the MAIN image; TODO(FIX-030): real open task count.
fun ProjectEntity.toSummary(myRole: ProjectRole) = ProjectSummary(
    id = id,
    brand = brand,
    model = model,
    version = version,
    year = year,
    colorHex = colorHex,
    myRole = myRole,
    mainImage = null,
    openTaskCount = 0,
)

// TODO(FIX-060): images; TODO(FIX-030): task counts; TODO(FIX-070): expenses total.
fun ProjectEntity.toDetail(myRole: ProjectRole, owner: UserEntity, memberCount: Long): ProjectDetail {
    val initial = (initialCost ?: BigDecimal.ZERO).money()
    val expensesTotal = BigDecimal.ZERO.money()
    return ProjectDetail(
        id = id,
        brand = brand,
        model = model,
        version = version,
        year = year,
        powerHp = powerHp,
        displacementCc = displacementCc,
        fuelType = fuelType,
        chassis = chassis,
        bodyType = bodyType,
        mileageKm = mileageKm,
        colorHex = colorHex,
        initialCost = initialCost?.money(),
        notes = notes,
        myRole = myRole,
        owner = owner.toUserRef(),
        images = ProjectImages(),
        memberCount = memberCount,
        taskCounts = TaskCounts(todo = 0, ready = 0, scheduled = 0, inProgress = 0, completed = 0),
        costSummary = CostSummary(
            initialCost = initial,
            expensesTotal = expensesTotal,
            totalInvested = initial + expensesTotal,
        ),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

/** Copies the (already validated) input onto the entity, trimming strings and turning blanks into null. */
fun ProjectEntity.updateFrom(input: ProjectInput) {
    brand = input.brand.trim()
    model = input.model.trim()
    version = input.version.clean()
    year = input.year
    powerHp = input.powerHp
    displacementCc = input.displacementCc
    fuelType = input.fuelType
    chassis = input.chassis.clean()
    bodyType = input.bodyType.clean()
    mileageKm = input.mileageKm
    colorHex = input.colorHex?.uppercase()
    initialCost = input.initialCost?.money()
    notes = input.notes.clean()
}

private fun String?.clean(): String? = this?.trim()?.ifEmpty { null }

private fun BigDecimal.money(): BigDecimal = setScale(2, RoundingMode.UNNECESSARY)
