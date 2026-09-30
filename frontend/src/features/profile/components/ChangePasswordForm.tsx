import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import { useChangePassword } from "@/features/auth/hooks";
import { changePasswordSchema, type ChangePasswordValues } from "@/features/auth/schemas";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";

/** Other sessions end on success; this one stays (docs/domain.md §3). */
export function ChangePasswordForm() {
  const { t } = useTranslation();
  const change = useChangePassword();
  const form = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: "", newPassword: "", confirmPassword: "" },
  });
  const { errors } = form.formState;

  const onSubmit = form.handleSubmit(({ currentPassword, newPassword }) =>
    change.mutate(
      { currentPassword, newPassword },
      {
        onSuccess: () => form.reset(),
        onError: (error) => {
          if (error instanceof ApiError && error.code === "CURRENT_PASSWORD_INVALID") {
            form.setError("currentPassword", {
              type: "server",
              message: "errors.codes.CURRENT_PASSWORD_INVALID",
            });
            return;
          }
          applyValidationErrors(error, form.setError, {
            currentPassword: "auth.validation.required",
            newPassword: "auth.validation.password",
          });
        },
      },
    ),
  );
  const showFormError =
    change.isError &&
    !(
      change.error instanceof ApiError &&
      ["VALIDATION_ERROR", "CURRENT_PASSWORD_INVALID"].includes(change.error.code)
    );

  return (
    <section className="rounded-2xl border bg-surface p-4">
      <h2 className="font-medium">{t("profile.password.title")}</h2>
      <p className="mt-1 text-sm text-text-secondary">{t("profile.password.description")}</p>
      <form onSubmit={onSubmit} noValidate className="mt-4 space-y-4">
        {showFormError ? <FormAlert>{t(errorMessageKey(change.error))}</FormAlert> : null}
        {change.isSuccess ? (
          <FormAlert variant="success">{t("profile.password.success")}</FormAlert>
        ) : null}
        <FormField
          label={t("auth.fields.currentPassword")}
          type="password"
          autoComplete="current-password"
          error={errors.currentPassword}
          {...form.register("currentPassword")}
        />
        <FormField
          label={t("auth.fields.newPassword")}
          hint={t("auth.hints.password")}
          type="password"
          autoComplete="new-password"
          error={errors.newPassword}
          {...form.register("newPassword")}
        />
        <FormField
          label={t("auth.fields.confirmPassword")}
          type="password"
          autoComplete="new-password"
          error={errors.confirmPassword}
          {...form.register("confirmPassword")}
        />
        <Button type="submit" className="w-full" disabled={change.isPending}>
          {t("profile.password.submit")}
        </Button>
      </form>
    </section>
  );
}
