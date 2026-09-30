import { AlertTriangle } from "lucide-react";
import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";

export function ErrorState({
  title,
  description,
  action,
}: {
  title?: string;
  description?: string;
  action?: ReactNode;
}) {
  const { t } = useTranslation();
  return (
    <div
      role="alert"
      className="flex flex-col items-center gap-3 rounded-2xl border bg-surface px-6 py-12 text-center"
    >
      <AlertTriangle className="size-8 text-danger" aria-hidden />
      <h2 className="text-lg font-semibold">{title ?? t("errors.generic.title")}</h2>
      <p className="max-w-sm text-text-secondary">
        {description ?? t("errors.generic.description")}
      </p>
      {action}
    </div>
  );
}
