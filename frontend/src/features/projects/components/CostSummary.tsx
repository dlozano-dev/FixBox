import { useTranslation } from "react-i18next";
import type { components } from "@/api/schema";
import { formatMoney } from "@/lib/format";

/** Purchase price + parts of completed tasks + expenses = total invested (computed by the backend, D-64). */
export function CostSummary({ costs }: { costs: components["schemas"]["CostSummary"] }) {
  const { t } = useTranslation();
  return (
    <section className="rounded-2xl border bg-surface p-4">
      <h2 className="font-medium">{t("projects.overview.costs")}</h2>
      <dl className="mt-3 space-y-2 text-sm">
        <div className="flex justify-between gap-4">
          <dt className="text-text-secondary">{t("projects.overview.initialCost")}</dt>
          <dd>{formatMoney(costs.initialCost)}</dd>
        </div>
        <div className="flex justify-between gap-4">
          <dt className="text-text-secondary">{t("projects.overview.partsTotal")}</dt>
          <dd>{formatMoney(costs.partsTotal)}</dd>
        </div>
        <div className="flex justify-between gap-4">
          <dt className="text-text-secondary">{t("projects.overview.expensesTotal")}</dt>
          <dd>{formatMoney(costs.expensesTotal)}</dd>
        </div>
        <div className="flex justify-between gap-4 border-t pt-2 font-semibold">
          <dt>{t("projects.overview.totalInvested")}</dt>
          <dd>{formatMoney(costs.totalInvested)}</dd>
        </div>
      </dl>
    </section>
  );
}
