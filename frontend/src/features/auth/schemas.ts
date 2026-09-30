import { z } from "zod";

// Mirror the backend rules (docs/domain.md §3) for UX only; the backend stays authoritative.
// Messages are i18n keys, translated where the error is shown.

const email = z.string().trim().min(1, "auth.validation.required").email("auth.validation.email");

const password = z
  .string()
  .min(10, "auth.validation.password")
  .max(128, "auth.validation.password")
  .regex(/\p{L}/u, "auth.validation.password")
  .regex(/\p{Nd}/u, "auth.validation.password");

export const loginSchema = z.object({
  email,
  password: z.string().min(1, "auth.validation.required"),
});

export const registerSchema = z.object({
  username: z.string().regex(/^[A-Za-z0-9_]{3,30}$/, "auth.validation.username"),
  email: email.max(255, "auth.validation.email"),
  password,
});

export const forgotPasswordSchema = z.object({ email });

export const resetPasswordSchema = z
  .object({ newPassword: password, confirmPassword: z.string() })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ["confirmPassword"],
    message: "auth.validation.passwordMatch",
  });

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, "auth.validation.required"),
    newPassword: password,
    confirmPassword: z.string(),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ["confirmPassword"],
    message: "auth.validation.passwordMatch",
  });

export type LoginValues = z.infer<typeof loginSchema>;
export type RegisterValues = z.infer<typeof registerSchema>;
export type ForgotPasswordValues = z.infer<typeof forgotPasswordSchema>;
export type ResetPasswordValues = z.infer<typeof resetPasswordSchema>;
export type ChangePasswordValues = z.infer<typeof changePasswordSchema>;
