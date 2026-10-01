import { useTranslation } from "react-i18next";
import type { components } from "@/api/schema";
import { cn } from "@/lib/utils";

type TaskStatus = components["schemas"]["TaskSummary"]["status"];

// docs/frontend.md §6: TODO gray, READY green, SCHEDULED purple, IN_PROGRESS amber, COMPLETED muted.
const STATUS_CLASSES: Record<TaskStatus, string> = {
  TODO: "bg-text-secondary/10 text-text-secondary",
  READY: "bg-success/10 text-success",
  SCHEDULED: "bg-primary/10 text-primary",
  IN_PROGRESS: "bg-warning/10 text-warning",
  COMPLETED: "border text-text-secondary",
};

export function StatusBadge({ status, className }: { status: TaskStatus; className?: string }) {
  const { t } = useTranslation();
  return (
    <span
      className={cn(
        "inline-flex shrink-0 items-center rounded-full px-2.5 py-1 text-xs font-medium",
        STATUS_CLASSES[status],
        className,
      )}
    >
      {t(`tasks.status.${status}`)}
    </span>
  );
}
