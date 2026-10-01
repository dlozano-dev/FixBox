import { ArrowLeft, Plus } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { Link, useParams } from "react-router";
import { PageHeader } from "@/components/PageHeader";
import { PageSkeleton } from "@/components/PageSkeleton";
import { Button } from "@/components/ui/button";
import { CarColorDot } from "@/features/projects/components/CarColorDot";
import { CostSummary } from "@/features/projects/components/CostSummary";
import { ProjectLoadError } from "@/features/projects/components/ProjectLoadError";
import { useProject } from "@/features/projects/hooks";
import { ExpenseList } from "../components/ExpenseList";
import { ExpenseSheet, type ExpenseSheetTarget } from "../components/ExpenseSheet";

/** Expenses of a car with its cost summary; only the owner adds, edits and deletes them. */
export default function ExpensesPage() {
  const { t } = useTranslation();
  const projectId = useParams().projectId!;
  const project = useProject(projectId);
  const [target, setTarget] = useState<ExpenseSheetTarget | null>(null);

  if (project.isPending) return <PageSkeleton />;
  if (project.isError) return <ProjectLoadError error={project.error} retry={project.refetch} />;

  const car = project.data;
  const isOwner = car.myRole === "OWNER";
  const sheetKey = target == null ? "closed" : target.mode === "add" ? "add" : target.expense.id;
  return (
    <div className="mx-auto max-w-2xl">
      <Link
        to={`/projects/${projectId}`}
        className="-ml-2 flex min-h-11 w-fit max-w-full min-w-0 items-center gap-2 rounded-xl px-2 text-sm font-medium text-text-secondary hover:text-text"
      >
        <ArrowLeft className="size-4 shrink-0" aria-hidden />
        <CarColorDot colorHex={car.colorHex} />
        <span className="truncate">
          {car.brand} {car.model}
        </span>
      </Link>
      <PageHeader title={t("pages.expenses.title")}>
        {isOwner ? (
          <Button onClick={() => setTarget({ mode: "add" })}>
            <Plus aria-hidden />
            {t("expenses.addButton")}
          </Button>
        ) : null}
      </PageHeader>
      <div className="space-y-6">
        <CostSummary costs={car.costSummary} />
        <ExpenseList
          projectId={projectId}
          onEdit={isOwner ? (expense) => setTarget({ mode: "edit", expense }) : undefined}
        />
      </div>
      {isOwner ? (
        <ExpenseSheet
          key={sheetKey}
          projectId={projectId}
          target={target}
          onClose={() => setTarget(null)}
        />
      ) : null}
    </div>
  );
}
