package com.fixbox.common.error

/**
 * Thrown by services for every business-rule failure; mapped to the error JSON by [GlobalExceptionHandler].
 * [details] is only meant for VALIDATION_ERROR checks that bean validation cannot express (field → message).
 */
class ApiException(
    val code: ErrorCode,
    message: String? = null,
    val details: Map<String, String>? = null,
) : RuntimeException(message ?: code.defaultMessage)
