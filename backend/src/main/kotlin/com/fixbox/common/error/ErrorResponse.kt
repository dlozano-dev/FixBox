package com.fixbox.common.error

import java.time.Instant

/** Standard error body, see docs/api.md §2. `details` is only filled for VALIDATION_ERROR. */
data class ErrorResponse(
    val code: ErrorCode,
    val message: String,
    val details: Map<String, String>?,
    val path: String,
    val timestamp: Instant,
)
