package com.fixbox.common.error

/** Thrown by services for every business-rule failure; mapped to the error JSON by [GlobalExceptionHandler]. */
class ApiException(val code: ErrorCode, message: String? = null) : RuntimeException(message ?: code.defaultMessage)
