package com.fixbox.task

/** What the current user may do with a task (`TaskDetail.allowedActions`, docs/api.md §8). */
enum class TaskAction {
    EDIT,
    DELETE,
    SCHEDULE,
    UNSCHEDULE,
    START,
    STOP,
    COMPLETE,
    JOIN,
    LEAVE,
}
