import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useSearchParams } from "react-router";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import { errorMessageKey } from "@/lib/apiErrors";
import { AuthCard } from "../components/AuthCard";
import { useLogin, useResendVerification } from "../hooks";
import { safeNextPath } from "../redirect";
import { loginSchema, type LoginValues } from "../schemas";

export default function LoginPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const next = searchParams.get("next");
  const login = useLogin();
  const resend = useResendVerification();
  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: "", password: "" },
  });
  const { errors } = form.formState;

  const onSubmit = form.handleSubmit((values) => {
    resend.reset();
    login.mutate(values, {
      onSuccess: () => void navigate(safeNextPath(next), { replace: true }),
    });
  });

  const notVerified = login.error instanceof ApiError && login.error.code === "EMAIL_NOT_VERIFIED";
  const registerLink = next ? `/register?next=${encodeURIComponent(next)}` : "/register";

  return (
    <AuthCard
      title={t("pages.login.title")}
      footer={
        <p>
          {t("auth.login.noAccount")}{" "}
          <Link to={registerLink} className="font-medium text-primary hover:underline">
            {t("auth.login.registerLink")}
          </Link>
        </p>
      }
    >
      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {login.isError && !notVerified ? (
          <FormAlert>{t(errorMessageKey(login.error))}</FormAlert>
        ) : null}
        {notVerified ? (
          <FormAlert variant={resend.isSuccess ? "success" : "error"}>
            <p>{t(resend.isSuccess ? "auth.login.resent" : "auth.login.notVerified")}</p>
            {!resend.isSuccess ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                disabled={resend.isPending}
                onClick={() => resend.mutate(form.getValues("email"))}
              >
                {t("auth.login.resend")}
              </Button>
            ) : null}
            {resend.isError ? <p>{t(errorMessageKey(resend.error))}</p> : null}
          </FormAlert>
        ) : null}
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
          type="password"
          autoComplete="current-password"
          error={errors.password}
          {...form.register("password")}
        />
        <div className="text-right">
          <Link to="/forgot-password" className="text-sm font-medium text-primary hover:underline">
            {t("auth.login.forgotLink")}
          </Link>
        </div>
        <Button type="submit" className="w-full" disabled={login.isPending}>
          {t("auth.login.submit")}
        </Button>
      </form>
    </AuthCard>
  );
}
