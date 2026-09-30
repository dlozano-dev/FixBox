import { zodResolver } from "@hookform/resolvers/zod";
import { CircleCheck, CircleX } from "lucide-react";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useSearchParams } from "react-router";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import { AuthCard } from "../components/AuthCard";
import { useResetPassword } from "../hooks";
import { resetPasswordSchema, type ResetPasswordValues } from "../schemas";

/** Opened from the reset email: `/reset-password?token=…`. */
export default function ResetPasswordPage() {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const token = searchParams.get("token");
  const reset = useResetPassword();
  const form = useForm<ResetPasswordValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: { newPassword: "", confirmPassword: "" },
  });
  const { errors } = form.formState;

  if (!token || (reset.error instanceof ApiError && reset.error.code === "INVALID_TOKEN")) {
    return (
      <AuthCard title={t("auth.reset.invalidTitle")}>
        <div className="flex flex-col items-center gap-4 text-center">
          <CircleX className="size-10 text-danger" aria-hidden />
          <p className="text-text-secondary">{t("auth.reset.invalidDescription")}</p>
          <Button asChild className="w-full">
            <Link to="/forgot-password">{t("auth.reset.requestNew")}</Link>
          </Button>
        </div>
      </AuthCard>
    );
  }

  if (reset.isSuccess) {
    return (
      <AuthCard title={t("auth.reset.successTitle")}>
        <div className="flex flex-col items-center gap-4 text-center">
          <CircleCheck className="size-10 text-success" aria-hidden />
          <p className="text-text-secondary">{t("auth.reset.successDescription")}</p>
          <Button asChild className="w-full">
            <Link to="/login">{t("auth.common.goToLogin")}</Link>
          </Button>
        </div>
      </AuthCard>
    );
  }

  const onSubmit = form.handleSubmit(({ newPassword }) =>
    reset.mutate(
      { token, newPassword },
      {
        onError: (error) =>
          applyValidationErrors(error, form.setError, { newPassword: "auth.validation.password" }),
      },
    ),
  );
  const showFormError =
    reset.isError && !(reset.error instanceof ApiError && reset.error.code === "VALIDATION_ERROR");

  return (
    <AuthCard title={t("pages.resetPassword.title")} description={t("auth.reset.description")}>
      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {showFormError ? <FormAlert>{t(errorMessageKey(reset.error))}</FormAlert> : null}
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
        <Button type="submit" className="w-full" disabled={reset.isPending}>
          {t("auth.reset.submit")}
        </Button>
      </form>
    </AuthCard>
  );
}
