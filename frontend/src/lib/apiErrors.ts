import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { ApiError, type ErrorCode } from "@/api/client";

/** Codes with their own message in `errors.codes.*`; anything else gets the generic error text. */
const CODES_WITH_MESSAGE: ErrorCode[] = [
  "INVALID_CREDENTIALS",
  "EMAIL_NOT_VERIFIED",
  "RATE_LIMITED",
  "USERNAME_TAKEN",
  "EMAIL_TAKEN",
  "INVALID_TOKEN",
  "CURRENT_PASSWORD_INVALID",
  "PROJECT_NOT_FOUND",
  "PROJECT_OWNER_REQUIRED",
  "VALIDATION_ERROR",
  "TASK_NOT_FOUND",
  "TASK_ITEM_NOT_FOUND",
  "EXPENSE_NOT_FOUND",
  "TASK_COMPLETED",
  "OWNER_CANNOT_LEAVE",
  "TASK_NOT_READY",
  "TASK_INVALID_TRANSITION",
  "TASK_PARTICIPANT_REQUIRED",
  "MEMBER_NOT_FOUND",
  "INVITATION_NOT_FOUND",
  "INVITATION_EXPIRED",
  "INVITATION_REVOKED",
  "IMAGE_UPLOAD_INVALID",
];

export function errorMessageKey(error: unknown): string {
  if (error instanceof ApiError && CODES_WITH_MESSAGE.includes(error.code)) {
    return `errors.codes.${error.code}`;
  }
  return "errors.generic.description";
}

/**
 * Puts VALIDATION_ERROR details on the matching form fields, using `fieldMessages[field]` as the
 * (i18n key) message. Returns true when at least one field was marked.
 */
export function applyValidationErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fieldMessages: Partial<Record<Path<T>, string>>,
): boolean {
  if (!(error instanceof ApiError) || error.code !== "VALIDATION_ERROR" || !error.details) {
    return false;
  }
  let marked = false;
  for (const field of Object.keys(error.details) as Path<T>[]) {
    const message = fieldMessages[field];
    if (message) {
      setError(field, { type: "server", message });
      marked = true;
    }
  }
  return marked;
}
