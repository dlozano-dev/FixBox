import { ChevronDown, ChevronUp, ClipboardList, Plus } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useSearchParams } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { FormAlert } from "@/components/FormAlert";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import {
  OPEN_STATUSES,
  useProjectTasks,
  useReorderTasks,
  type TaskCategory,
  type TaskStatus,
  type TaskSummary,
} from "../hooks";
import { CreateTaskSheet } from "./CreateTaskSheet";
import { TaskCard } from "./TaskCard";

/** "OPEN" = every open task in manual order (the default); otherwise one status, incl. COMPLETED. */
type StatusFilter = "OPEN" | TaskStatus;
const STATUS_FILTERS: StatusFilter[] = ["OPEN", ...OPEN_STATUSES, "COMPLETED"];

/** Task list of one category of a car. The status filter lives in `?status=`. */
export function TaskList({ projectId, category }: { projectId: string; category: TaskCategory }) {
  const { t } = useTranslation();
  const [searchParams, setSearchParams] = useSearchParams();
  const [createOpen, setCreateOpen] = useState(false);
  const filter: StatusFilter =
    STATUS_FILTERS.find((value) => value === searchParams.get("status")) ?? "OPEN";
  const tasks = useProjectTasks(projectId, category, filter === "OPEN" ? [] : [filter]);
  const reorder = useReorderTasks(projectId);

  const selectFilter = (value: StatusFilter) =>
    setSearchParams(
      (params) => {
        if (value === "OPEN") params.delete("status");
        else params.set("status", value);
        return params;
      },
      { replace: true },
    );

  // Only the full open list can be reordered: the API takes every open task of the category.
  const canReorder = filter === "OPEN";
  const move = (list: TaskSummary[], index: number, offset: -1 | 1) => {
    const ids = list.map((task) => task.id);
    [ids[index], ids[index + offset]] = [ids[index + offset]!, ids[index]!];
    reorder.mutate({ category, taskIds: ids });
  };

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between gap-3">
        <h2 className="font-medium">{t("tasks.list.title")}</h2>
        <Button onClick={() => setCreateOpen(true)}>
          <Plus aria-hidden />
          {t("tasks.create.button")}
        </Button>
      </div>

      <div
        role="group"
        aria-label={t("tasks.filter.label")}
        className="-mx-4 flex [scrollbar-width:none] gap-2 overflow-x-auto px-4 md:mx-0 md:flex-wrap md:px-0"
      >
        {STATUS_FILTERS.map((value) => (
          <button
            key={value}
            type="button"
            aria-pressed={value === filter}
            onClick={() => selectFilter(value)}
            className={cn(
              "h-11 shrink-0 cursor-pointer rounded-full border px-4 text-sm font-medium whitespace-nowrap transition-colors outline-none focus-visible:ring-[3px] focus-visible:ring-primary/40",
              value === filter
                ? "border-primary bg-primary text-primary-foreground"
                : "bg-surface text-text-secondary hover:bg-primary/5 hover:text-text",
            )}
          >
            {t(`tasks.filter.${value}`)}
          </button>
        ))}
      </div>

      {reorder.isError ? <FormAlert>{t("tasks.list.reorderError")}</FormAlert> : null}

      {tasks.isPending ? (
        <ListSkeleton />
      ) : tasks.isError ? (
        <ErrorState
          action={
            <Button variant="outline" onClick={() => void tasks.refetch()}>
              {t("common.retry")}
            </Button>
          }
        />
      ) : tasks.data.items.length === 0 ? (
        <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed bg-surface px-6 py-10 text-center">
          <ClipboardList className="size-8 text-primary" strokeWidth={1.5} aria-hidden />
          <p className="max-w-sm text-text-secondary">
            {filter === "OPEN"
              ? t("tasks.list.empty", { category: t(`tasks.category.${category}`) })
              : t("tasks.list.emptyFiltered")}
          </p>
        </div>
      ) : (
        <ul className="space-y-3">
          {tasks.data.items.map((task, index, list) => (
            <li key={task.id} className="flex items-stretch gap-2">
              <TaskCard task={task} />
              {canReorder && list.length > 1 ? (
                <div className="flex flex-col justify-center gap-1">
                  <Button
                    variant="ghost"
                    size="icon"
                    aria-label={t("tasks.list.moveUp", { title: task.title })}
                    disabled={index === 0 || reorder.isPending}
                    onClick={() => move(list, index, -1)}
                  >
                    <ChevronUp aria-hidden />
                  </Button>
                  <Button
                    variant="ghost"
                    size="icon"
                    aria-label={t("tasks.list.moveDown", { title: task.title })}
                    disabled={index === list.length - 1 || reorder.isPending}
                    onClick={() => move(list, index, 1)}
                  >
                    <ChevronDown aria-hidden />
                  </Button>
                </div>
              ) : null}
            </li>
          ))}
        </ul>
      )}

      <CreateTaskSheet
        projectId={projectId}
        category={category}
        open={createOpen}
        onOpenChange={setCreateOpen}
      />
    </div>
  );
}

function ListSkeleton() {
  const { t } = useTranslation();
  return (
    <div role="status" aria-live="polite" className="space-y-3">
      <span className="sr-only">{t("common.loading")}</span>
      {[0, 1, 2].map((key) => (
        <div key={key} className="h-24 rounded-2xl bg-border motion-safe:animate-pulse" />
      ))}
    </div>
  );
}
