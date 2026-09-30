import { zodResolver } from "@hookform/resolvers/zod";
import { MailCheck } from "lucide-react";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import { errorMessageKey } from "@/lib/apiErrors";
import { AuthCard } from "../components/AuthCard";
import { useForgotPassword } from "../hooks";
import { forgotPasswordSchema, type ForgotPasswordValues } from "../schemas";

export default function ForgotPasswordPage() {
  const { t } = useTranslation();
  const forgot = useForgotPassword();
  const form = useForm<ForgotPasswordValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: "" },
  });

  const backToLogin = (
    <Link to="/login" className="font-medium text-primary hover:underline">
      {t("auth.common.backToLogin")}
    </Link>
  );

  if (forgot.isSuccess) {
    // The API answers 204 whether or not the account exists, and so does this screen.
    return (
      <AuthCard title={t("auth.forgot.sentTitle")} footer={backToLogin}>
        <div className="flex flex-col items-center gap-4 text-center">
          <MailCheck className="size-10 text-primary" aria-hidden />
          <p className="text-text-secondary">
            {t("auth.forgot.sentDescription", { email: forgot.variables })}
          </p>
        </div>
      </AuthCard>
    );
  }

  return (
    <AuthCard
      title={t("pages.forgotPassword.title")}
      description={t("auth.forgot.description")}
      footer={backToLogin}
    >
      <form
        onSubmit={form.handleSubmit(({ email }) => forgot.mutate(email))}
        noValidate
        className="space-y-4"
      >
        {forgot.isError ? <FormAlert>{t(errorMessageKey(forgot.error))}</FormAlert> : null}
        <FormField
          label={t("auth.fields.email")}
          type="email"
          autoComplete="email"
          inputMode="email"
          error={form.formState.errors.email}
          {...form.register("email")}
        />
        <Button type="submit" className="w-full" disabled={forgot.isPending}>
          {t("auth.forgot.submit")}
        </Button>
      </form>
    </AuthCard>
  );
}
