package com.fixbox.common.security

import org.springframework.security.core.Authentication
import java.util.UUID

/**
 * The session principal is the user id as a string (set at login), so `Authentication.name` is the id
 * and Spring Session indexes sessions by it (used to invalidate other sessions of a user).
 */
fun Authentication.userId(): UUID = UUID.fromString(name)
