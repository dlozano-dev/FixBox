package com.fixbox.project

import com.fixbox.common.web.ImageUrls
import com.fixbox.user.UserRef
import java.math.BigDecimal
import java.math.RoundingMode

fun ProjectEntity.toSummary(myRole: ProjectRole, openTaskCount: Long, mainImage: ImageUrls?) = ProjectSummary(
    id = id,
    brand = brand,
    model = model,
    version = version,
    year = year,
    colorHex = colorHex,
    myRole = myRole,
    mainImage = mainImage,
    openTaskCount = openTaskCount,
)

/**
 * [expensesTotal] is the SQL sum of the car's expenses, [partsTotal] the unrounded cost of the parts of its completed tasks;
 * totalInvested = initialCost + partsTotal + expensesTotal (domain.md §12, D-64).
 */
fun ProjectEntity.toDetail(
    myRole: ProjectRole,
    owner: UserRef,
    images: ProjectImages,
    memberCount: Long,
    taskCounts: TaskCounts,
    expensesTotal: BigDecimal,
    partsTotal: BigDecimal,
): ProjectDetail {
    val initial = (initialCost ?: BigDecimal.ZERO).money()
    val expenses = expensesTotal.money()
    val parts = partsTotal.setScale(2, RoundingMode.HALF_UP)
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
        owner = owner,
        images = images,
        memberCount = memberCount,
        taskCounts = taskCounts,
        costSummary = CostSummary(
            initialCost = initial,
            partsTotal = parts,
            expensesTotal = expenses,
            totalInvested = initial + parts + expenses,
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
