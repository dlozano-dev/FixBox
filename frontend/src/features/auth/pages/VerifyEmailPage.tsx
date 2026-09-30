import { CircleCheck, CircleX, LoaderCircle } from "lucide-react";
import { useEffect, useRef, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { Link, useSearchParams } from "react-router";
import { Button } from "@/components/ui/button";
import { AuthCard } from "../components/AuthCard";
import { useVerifyEmail } from "../hooks";

/** Opened from the verification email: `/verify-email?token=…`. */
export default function VerifyEmailPage() {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const token = searchParams.get("token");
  const verify = useVerifyEmail();
  const { mutate } = verify;
  const sent = useRef(false);

  useEffect(() => {
    // Tokens are single-use: never send one twice (StrictMode runs effects twice in dev).
    if (!token || sent.current) return;
    sent.current = true;
    mutate(token);
  }, [token, mutate]);

  if (verify.isSuccess) {
    return (
      <Result
        icon={<CircleCheck className="size-10 text-success" aria-hidden />}
        title={t("auth.verify.successTitle")}
        description={t("auth.verify.successDescription")}
      />
    );
  }
  if (!token || verify.isError) {
    return (
      <Result
        icon={<CircleX className="size-10 text-danger" aria-hidden />}
        title={t("auth.verify.failedTitle")}
        description={t("auth.verify.failedDescription")}
      />
    );
  }
  return (
    <AuthCard title={t("pages.verifyEmail.title")}>
      <div role="status" className="flex items-center justify-center gap-3 text-text-secondary">
        <LoaderCircle className="size-5 animate-spin motion-reduce:animate-none" aria-hidden />
        {t("auth.verify.verifying")}
      </div>
    </AuthCard>
  );
}

function Result({
  icon,
  title,
  description,
}: {
  icon: ReactNode;
  title: string;
  description: string;
}) {
  const { t } = useTranslation();
  return (
    <AuthCard title={title}>
      <div className="flex flex-col items-center gap-4 text-center">
        {icon}
        <p className="text-text-secondary">{description}</p>
        <Button asChild className="w-full">
          <Link to="/login">{t("auth.common.goToLogin")}</Link>
        </Button>
      </div>
    </AuthCard>
  );
}
