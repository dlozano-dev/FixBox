import { zodResolver } from "@hookform/resolvers/zod";
import { MailCheck } from "lucide-react";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useSearchParams } from "react-router";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import i18n from "@/i18n";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import { AuthCard } from "../components/AuthCard";
import { useRegister, useResendVerification } from "../hooks";
import { registerSchema, type RegisterValues } from "../schemas";

export default function RegisterPage() {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const next = searchParams.get("next");
  const register = useRegister();
  const [sentTo, setSentTo] = useState<string | null>(null);
  const form = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { username: "", email: "", password: "" },
  });
  const { errors } = form.formState;

  const onSubmit = form.handleSubmit((values) => {
    register.mutate(
      { ...values, language: i18n.resolvedLanguage === "es" ? "ES" : "EN" },
      {
        onSuccess: () => setSentTo(values.email.trim()),
        onError: (error) => {
          if (error instanceof ApiError && error.code === "USERNAME_TAKEN") {
            form.setError("username", { type: "server", message: "errors.codes.USERNAME_TAKEN" });
          } else if (error instanceof ApiError && error.code === "EMAIL_TAKEN") {
            form.setError("email", { type: "server", message: "errors.codes.EMAIL_TAKEN" });
          } else {
            applyValidationErrors(error, form.setError, {
              username: "auth.validation.username",
              email: "auth.validation.email",
              password: "auth.validation.password",
            });
          }
        },
      },
    );
  });

  const loginLink = next ? `/login?next=${encodeURIComponent(next)}` : "/login";
  if (sentTo) return <CheckYourEmail email={sentTo} loginLink={loginLink} />;

  // Field-level codes are shown on their field; anything else above the form.
  const showFormError =
    register.isError &&
    !(
      register.error instanceof ApiError &&
      ["USERNAME_TAKEN", "EMAIL_TAKEN", "VALIDATION_ERROR"].includes(register.error.code)
    );
  return (
    <AuthCard
      title={t("pages.register.title")}
      footer={
        <p>
          {t("auth.register.haveAccount")}{" "}
          <Link to={loginLink} className="font-medium text-primary hover:underline">
            {t("auth.register.loginLink")}
          </Link>
        </p>
      }
    >
      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {showFormError ? <FormAlert>{t(errorMessageKey(register.error))}</FormAlert> : null}
        <FormField
          label={t("auth.fields.username")}
          hint={t("auth.hints.username")}
          autoComplete="username"
          autoCapitalize="none"
          error={errors.username}
          {...form.register("username")}
        />
        <FormField
          label={t("auth.fields.email")}
          type="email"
          autoComplete="email"
          inputMode="email"
          error={errors.email}
          {...form.register("email")}
        />
        <FormField
          label={t("auth.fields.password")}
          hint={t("auth.hints.password")}
          type="password"
          autoComplete="new-password"
          error={errors.password}
          {...form.register("password")}
        />
        <Button type="submit" className="w-full" disabled={register.isPending}>
          {t("auth.register.submit")}
        </Button>
      </form>
    </AuthCard>
  );
}

/** `loginLink` keeps `?next=`, so e.g. an invitation opens again after verifying and logging in. */
function CheckYourEmail({ email, loginLink }: { email: string; loginLink: string }) {
  const { t } = useTranslation();
  const resend = useResendVerification();
  return (
    <AuthCard
      title={t("auth.register.sentTitle")}
      footer={
        <Link to={loginLink} className="font-medium text-primary hover:underline">
          {t("auth.common.goToLogin")}
        </Link>
      }
    >
      <div className="flex flex-col items-center gap-4 text-center">
        <MailCheck className="size-10 text-primary" aria-hidden />
        <p className="text-text-secondary">{t("auth.register.sentDescription", { email })}</p>
        {resend.isSuccess ? (
          <FormAlert variant="success">{t("auth.login.resent")}</FormAlert>
        ) : (
          <Button
            variant="outline"
            disabled={resend.isPending}
            onClick={() => resend.mutate(email)}
          >
            {t("auth.login.resend")}
          </Button>
        )}
        {resend.isError ? <FormAlert>{t(errorMessageKey(resend.error))}</FormAlert> : null}
      </div>
    </AuthCard>
  );
}
