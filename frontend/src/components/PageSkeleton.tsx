import { useTranslation } from "react-i18next";

export function PageSkeleton() {
  const { t } = useTranslation();
  return (
    <div role="status" aria-live="polite" className="space-y-4">
      <span className="sr-only">{t("common.loading")}</span>
      <div className="h-8 w-1/2 rounded-lg bg-border motion-safe:animate-pulse" />
      <div className="h-32 rounded-2xl bg-border motion-safe:animate-pulse" />
      <div className="h-32 rounded-2xl bg-border motion-safe:animate-pulse" />
    </div>
  );
}
