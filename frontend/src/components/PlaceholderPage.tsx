import { Construction } from "lucide-react";
import { useTranslation } from "react-i18next";
import { PageHeader } from "./PageHeader";

/** Temporary screen used by routes whose feature task hasn't been built yet. */
export function PlaceholderPage({ titleKey }: { titleKey: string }) {
  const { t } = useTranslation();
  return (
    <>
      <PageHeader title={t(titleKey)} />
      <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed bg-surface px-6 py-12 text-center text-text-secondary">
        <Construction className="size-8 text-primary" aria-hidden />
        <p>{t("common.comingSoon")}</p>
      </div>
    </>
  );
}
