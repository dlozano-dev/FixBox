package com.fixbox.common.error

import io.swagger.v3.oas.annotations.media.Schema
import org.springframework.http.HttpStatus

/** Mirrors the error table in docs/api.md §2. Adding a code = add it there too. */
@Schema(enumAsRef = true)
enum class ErrorCode(val status: HttpStatus, val defaultMessage: String) {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Request validation failed"),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),
    INVALID_TOKEN(HttpStatus.BAD_REQUEST, "Token is invalid or expired"),
    CURRENT_PASSWORD_INVALID(HttpStatus.BAD_REQUEST, "Current password is incorrect"),
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "Authentication required"),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password"),
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "Email address not verified"),
    CSRF_INVALID(HttpStatus.FORBIDDEN, "Missing or invalid CSRF token"),
    PROJECT_OWNER_REQUIRED(HttpStatus.FORBIDDEN, "Only the car owner can do this"),
    TASK_PARTICIPANT_REQUIRED(HttpStatus.FORBIDDEN, "Only task participants can do this"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "Car not found"),
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "Task not found"),
    TASK_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "Task item not found"),
    EXPENSE_NOT_FOUND(HttpStatus.NOT_FOUND, "Expense not found"),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "Member not found"),
    INVITATION_NOT_FOUND(HttpStatus.NOT_FOUND, "Invitation not found"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "Username is already taken"),
    EMAIL_TAKEN(HttpStatus.CONFLICT, "Email is already registered"),
    INVITATION_EXPIRED(HttpStatus.UNPROCESSABLE_CONTENT, "Invitation has expired"),
    INVITATION_REVOKED(HttpStatus.UNPROCESSABLE_CONTENT, "Invitation has been revoked"),
    OWNER_CANNOT_LEAVE(HttpStatus.UNPROCESSABLE_CONTENT, "The owner cannot leave"),
    TASK_COMPLETED(HttpStatus.UNPROCESSABLE_CONTENT, "Completed tasks cannot be changed"),
    TASK_NOT_READY(HttpStatus.UNPROCESSABLE_CONTENT, "Task is not ready"),
    TASK_INVALID_TRANSITION(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid task status change"),
    IMAGE_UPLOAD_INVALID(HttpStatus.UNPROCESSABLE_CONTENT, "Uploaded image is invalid"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error"),
}
