package com.fixbox.task

import com.fixbox.project.ProjectEntity
import com.fixbox.project.ProjectRole
import com.fixbox.user.UserEntity
import com.fixbox.user.UserRef
import com.fixbox.user.toUserRef
import java.math.BigDecimal
import java.math.RoundingMode

fun TaskEntity.toSummary(counts: ItemCounts?, participants: List<UserRef>) = TaskSummary(
    id = id,
    projectId = projectId,
    category = category,
    title = title,
    priority = priority,
    status = status,
    sortOrder = sortOrder,
    itemCount = counts?.itemCount ?: 0,
    availableItemCount = counts?.availableItemCount ?: 0,
    participants = participants,
    scheduledStartAt = scheduledStartAt,
    scheduledDurationMinutes = scheduledDurationMinutes,
)

fun TaskEntity.toDetail(
    project: ProjectEntity,
    myRole: ProjectRole,
    items: List<TaskItemEntity>,
    participants: List<UserEntity>,
    createdBy: UserEntity,
    allowedActions: List<TaskAction>,
) = TaskDetail(
    id = id,
    projectId = projectId,
    category = category,
    title = title,
    priority = priority,
    status = status,
    sortOrder = sortOrder,
    itemCount = items.size.toLong(),
    availableItemCount = items.count { it.available }.toLong(),
    participants = participants.map { it.toUserRef() },
    scheduledStartAt = scheduledStartAt,
    scheduledDurationMinutes = scheduledDurationMinutes,
    description = description,
    estimatedDurationMinutes = estimatedDurationMinutes,
    items = items.map { it.toDto() },
    estimatedPartsCost = items
        .filter { it.type == TaskItemType.PART && it.unitPrice != null }
        .fold(BigDecimal.ZERO) { sum, item -> sum + item.quantity * item.unitPrice!! }
        .setScale(2, RoundingMode.HALF_UP),
    project = TaskProject(
        id = project.id,
        brand = project.brand,
        model = project.model,
        colorHex = project.colorHex,
        myRole = myRole,
    ),
    allowedActions = allowedActions,
    createdBy = createdBy.toUserRef(),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun TaskItemEntity.toDto() = TaskItem(
    id = id,
    type = type,
    name = name,
    quantity = quantity,
    unitPrice = unitPrice,
    url = url,
    notes = notes,
    available = available,
    sortOrder = sortOrder,
)

/** Copies the editable fields of the (already validated) input; category changes are handled by the service. */
fun TaskEntity.updateFrom(input: TaskInput) {
    title = input.title.trim()
    description = input.description?.trim()?.ifEmpty { null }
    priority = input.priority ?: TaskPriority.MEDIUM
    estimatedDurationMinutes = input.estimatedDurationMinutes
}

/** Copies the editable fields of the (already validated) input; type changes and `sortOrder` are handled by the service. */
fun TaskItemEntity.updateFrom(input: TaskItemInput) {
    name = input.name.trim()
    quantity = input.quantity ?: BigDecimal.ONE
    unitPrice = input.unitPrice
    url = input.url?.trim()?.ifEmpty { null }
    notes = input.notes?.trim()?.ifEmpty { null }
    available = input.available ?: false
}
