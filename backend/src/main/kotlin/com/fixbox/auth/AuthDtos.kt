package com.fixbox.auth

import com.fixbox.user.Language
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

// Request fields are non-null so they are `required` in the spec; a missing field is MALFORMED_REQUEST,
// a present but invalid one is VALIDATION_ERROR with details.

/** Password rules from docs/domain.md �3 (length via @Size(min = 10, max = 128)). */
private const val PASSWORD_PATTERN = "^(?=.*\\p{L})(?=.*\\p{Nd}).*$"

data class CsrfTokenResponse(val token: String)

data class RegisterRequest(
    /** Stored lowercase, so upper-case letters are accepted and folded. */
    @field:Pattern(regexp = "^[A-Za-z0-9_]{3,30}$", message = "must be 3-30 letters, digits or underscores")
    val username: String,
    @field:NotBlank @field:Email @field:Size(max = 255)
    val email: String,
    @field:Size(min = 10, max = 128)
    @field:Pattern(regexp = PASSWORD_PATTERN, message = "must contain a letter and a digit")
    val password: String,
    /** Defaults to EN. */
    val language: Language? = null,
)

data class VerifyEmailRequest(
    @field:NotBlank @field:Size(max = 100)
    val token: String,
)

data class ResendVerificationRequest(
    @field:NotBlank @field:Email @field:Size(max = 255)
    val email: String,
)

data class LoginRequest(
    @field:NotBlank @field:Size(max = 255)
    val email: String,
    @field:NotBlank @field:Size(max = 128)
    val password: String,
)

data class ForgotPasswordRequest(
    @field:NotBlank @field:Email @field:Size(max = 255)
    val email: String,
)

data class ResetPasswordRequest(
    @field:NotBlank @field:Size(max = 100)
    val token: String,
    /** Same rules as the register password. */
    @field:Size(min = 10, max = 128)
    @field:Pattern(regexp = PASSWORD_PATTERN, message = "must contain a letter and a digit")
    val newPassword: String,
)

data class ChangePasswordRequest(
    @field:NotBlank @field:Size(max = 128)
    val currentPassword: String,
    /** Same rules as the register password. */
    @field:Size(min = 10, max = 128)
    @field:Pattern(regexp = PASSWORD_PATTERN, message = "must contain a letter and a digit")
    val newPassword: String,
)
