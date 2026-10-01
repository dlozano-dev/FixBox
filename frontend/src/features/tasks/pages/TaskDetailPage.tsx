import { ArrowLeft, CalendarClock, Plus } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "@/api/client";
import { ErrorState } from "@/components/ErrorState";
import { PageSkeleton } from "@/components/PageSkeleton";
import { StatusBadge } from "@/components/StatusBadge";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";
import { CarColorDot } from "@/features/projects/components/CarColorDot";
import { errorMessageKey } from "@/lib/apiErrors";
import { formatDateTime, formatMoney } from "@/lib/format";
import { DeleteTaskDialog } from "../components/DeleteTaskDialog";
import { ItemSheet, type ItemSheetTarget } from "../components/ItemSheet";
import { TaskInlineFields } from "../components/TaskInlineFields";
import { TaskItemRow } from "../components/TaskItemRow";
import { TaskParticipants } from "../components/TaskParticipants";
import { useTask, useToggleTaskItem, type TaskDetail, type TaskItemType } from "../hooks";

// TODO(FIX-042): Schedule / Reschedule / Unschedule / Start / Stop / Complete from `allowedActions`.
// TODO(FIX-053): live polling of this query.
export default function TaskDetailPage() {
  const { t } = useTranslation();
  const taskId = useParams().taskId!;
  const navigate = useNavigate();
  const task = useTask(taskId);

  if (task.isPending) return <PageSkeleton />;
  if (task.isError) return <TaskLoadError error={task.error} retry={task.refetch} />;

  const detail = task.data;
  const carPath = `/projects/${detail.projectId}?category=${detail.category}`;
  return (
    <div className="space-y-6">
      <h1 className="sr-only">{detail.title || t("pages.taskDetail.title")}</h1>
      <div className="flex items-center justify-between gap-3">
        <Link
          to={carPath}
          className="-ml-2 flex min-h-11 min-w-0 items-center gap-2 rounded-xl px-2 text-sm font-medium text-text-secondary hover:text-text"
        >
          <ArrowLeft className="size-4 shrink-0" aria-hidden />
          <CarColorDot colorHex={detail.project.colorHex} />
          <span className="truncate">
            {detail.project.brand} {detail.project.model}
          </span>
        </Link>
        <StatusBadge status={detail.status} />
      </div>

      <StatusReason task={detail} />
      <TaskInlineFields key={detail.id} task={detail} />
      <ItemSections task={detail} />
      <TaskParticipants task={detail} />

      {detail.allowedActions.includes("DELETE") ? (
        <DeleteTaskDialog task={detail} onDeleted={() => void navigate(carPath)} />
      ) : null}
    </div>
  );
}

/** Why the task is not ready ("Missing: …"), or when it is scheduled. */
function StatusReason({ task }: { task: TaskDetail }) {
  const { t } = useTranslation();
  const missing = task.items.filter((item) => !item.available).map((item) => item.name);
  if (task.status === "TODO" && missing.length > 0) {
    return (
      <p className="rounded-xl border border-warning/40 bg-warning/10 px-3 py-2.5 text-sm">
        {t("tasks.detail.missing", { names: missing.join(", ") })}
      </p>
    );
  }
  if (task.scheduledStartAt) {
    return (
      <p className="flex items-center gap-2 text-sm text-text-secondary">
        <CalendarClock className="size-4" aria-hidden />
        <time dateTime={task.scheduledStartAt}>{formatDateTime(task.scheduledStartAt)}</time>
        {task.scheduledDurationMinutes != null
          ? ` · ${t("tasks.detail.minutes", { count: task.scheduledDurationMinutes })}`
          : null}
      </p>
    );
  }
  return null;
}

const ITEM_SECTIONS: TaskItemType[] = ["PART", "TOOL"];

function ItemSections({ task }: { task: TaskDetail }) {
  const { t } = useTranslation();
  const toast = useToast();
  const toggleItem = useToggleTaskItem(task.id);
  const [target, setTarget] = useState<ItemSheetTarget | null>(null);
  const editable = task.allowedActions.includes("EDIT");

  const toggle = (itemId: string, available: boolean) =>
    toggleItem.mutate(
      { itemId, available },
      {
        onError: (error) => toast(`${t("tasks.items.toggleError")} ${t(errorMessageKey(error))}`),
      },
    );

  const sheetKey =
    target == null ? "closed" : target.mode === "add" ? `add-${target.type}` : target.item.id;
  return (
    <>
      {ITEM_SECTIONS.map((type) => {
        const items = task.items.filter((item) => item.type === type);
        return (
          <section
            key={type}
            aria-labelledby={`items-${type}`}
            className="rounded-2xl border bg-surface p-4"
          >
            <div className="flex min-h-11 items-center justify-between gap-3">
              <h2 id={`items-${type}`} className="font-medium">
                {t(`tasks.items.section.${type}`)}
                {items.length > 0 ? (
                  <span className="ml-2 text-sm font-normal text-text-secondary">
                    {items.filter((item) => item.available).length}/{items.length}
                  </span>
                ) : null}
              </h2>
              {editable ? (
                <Button
                  size="sm"
                  variant="outline"
                  className="h-11"
                  onClick={() => setTarget({ mode: "add", type })}
                >
                  <Plus aria-hidden />
                  {t(`tasks.items.addButton.${type}`)}
                </Button>
              ) : null}
            </div>
            {items.length > 0 ? (
              <ul className="mt-1 divide-y">
                {items.map((item) => (
                  <TaskItemRow
                    key={item.id}
                    item={item}
                    editable={editable}
                    onToggle={(available) => toggle(item.id, available)}
                    onEdit={() => setTarget({ mode: "edit", item })}
                  />
                ))}
              </ul>
            ) : (
              <p className="mt-1 text-sm text-text-secondary">{t(`tasks.items.empty.${type}`)}</p>
            )}
            {type === "PART" && items.length > 0 ? (
              <p className="mt-2 flex justify-between gap-4 border-t pt-3 text-sm">
                <span className="text-text-secondary">{t("tasks.items.estimatedCost")}</span>
                <span className="font-medium">{formatMoney(task.estimatedPartsCost)}</span>
              </p>
            ) : null}
          </section>
        );
      })}
      <ItemSheet key={sheetKey} taskId={task.id} target={target} onClose={() => setTarget(null)} />
    </>
  );
}

/** Unknown tasks and tasks of cars you're not in look the same (TASK_NOT_FOUND, D-39). */
function TaskLoadError({ error, retry }: { error: unknown; retry: () => unknown }) {
  const { t } = useTranslation();
  if (error instanceof ApiError && error.code === "TASK_NOT_FOUND") {
    return (
      <ErrorState
        title={t("tasks.notFound.title")}
        description={t("tasks.notFound.description")}
        action={
          <Button asChild variant="outline">
            <Link to="/">{t("common.backHome")}</Link>
          </Button>
        }
      />
    );
  }
  return (
    <ErrorState
      action={
        <Button variant="outline" onClick={() => void retry()}>
          {t("common.retry")}
        </Button>
      }
    />
  );
}
