import { ArrowDown, ArrowUp, CalendarClock, Equal, Package, type LucideIcon } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { Avatar } from "@/components/Avatar";
import { StatusBadge } from "@/components/StatusBadge";
import { formatDateTime } from "@/lib/format";
import { cn } from "@/lib/utils";
import type { TaskPriority, TaskSummary } from "../hooks";

const PRIORITY_ICONS: Record<TaskPriority, { icon: LucideIcon; className: string }> = {
  HIGH: { icon: ArrowUp, className: "text-danger" },
  MEDIUM: { icon: Equal, className: "text-text-secondary" },
  LOW: { icon: ArrowDown, className: "text-text-secondary" },
};

/** Max avatars before "+N". */
const MAX_AVATARS = 3;

/** Title, priority, status, items progress, participants and schedule of a task; opens the task. */
export function TaskCard({ task }: { task: TaskSummary }) {
  const { t } = useTranslation();
  const priority = PRIORITY_ICONS[task.priority];
  const PriorityIcon = priority.icon;
  const hiddenParticipants = task.participants.length - MAX_AVATARS;

  return (
    <Link
      to={`/tasks/${task.id}`}
      className="block min-w-0 flex-1 rounded-2xl border bg-surface p-4 transition-colors outline-none hover:border-primary/40 focus-visible:ring-[3px] focus-visible:ring-primary/40"
    >
      <div className="flex items-start justify-between gap-3">
        <h3 className="min-w-0 font-medium break-words">{task.title}</h3>
        <StatusBadge status={task.status} />
      </div>

      <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-sm text-text-secondary">
        <span className="flex items-center gap-1">
          <PriorityIcon className={cn("size-4", priority.className)} aria-hidden />
          {t(`tasks.priority.${task.priority}`)}
        </span>
        {task.itemCount > 0 ? (
          <span
            className="flex items-center gap-1"
            aria-label={t("tasks.card.itemsLabel", {
              available: task.availableItemCount,
              total: task.itemCount,
            })}
          >
            <Package className="size-4" aria-hidden />
            <span aria-hidden>
              {task.availableItemCount}/{task.itemCount}
            </span>
          </span>
        ) : null}
        {task.scheduledStartAt ? (
          <span className="flex items-center gap-1">
            <CalendarClock className="size-4" aria-hidden />
            <time dateTime={task.scheduledStartAt}>{formatDateTime(task.scheduledStartAt)}</time>
          </span>
        ) : null}
        {task.participants.length > 0 ? (
          <span className="ml-auto flex items-center">
            <span className="sr-only">
              {t("tasks.card.participants", {
                names: task.participants.map((user) => user.username).join(", "),
              })}
            </span>
            <span className="flex -space-x-2" aria-hidden>
              {task.participants.slice(0, MAX_AVATARS).map((user) => (
                <Avatar key={user.id} user={user} />
              ))}
              {hiddenParticipants > 0 ? (
                <span className="flex size-7 items-center justify-center rounded-full bg-border text-xs font-medium ring-2 ring-surface">
                  +{hiddenParticipants}
                </span>
              ) : null}
            </span>
          </span>
        ) : null}
      </div>
    </Link>
  );
}
