package com.fixbox.task

/** domain.md §2 §9. TODO/READY are derived by the backend; only `TaskWorkflow` changes a status. */
enum class TaskStatus {
    TODO,
    READY,
    SCHEDULED,
    IN_PROGRESS,
    COMPLETED,
}
