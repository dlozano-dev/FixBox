package com.fixbox.auth

import java.time.Duration

/** Purpose of an [AuthTokenEntity] and how long it stays valid (domain.md §3). */
enum class AuthTokenType(val lifetime: Duration) {
    EMAIL_VERIFICATION(Duration.ofHours(24)),
    PASSWORD_RESET(Duration.ofHours(1)),
}
