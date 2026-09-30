package com.fixbox.project

/** domain.md §2. Every project has exactly one OWNER membership (enforced by the service layer). */
enum class ProjectRole {
    OWNER,
    MEMBER,
}
