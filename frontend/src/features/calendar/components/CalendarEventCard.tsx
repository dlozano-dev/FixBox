import { addMinutes } from "date-fns";
import { Link } from "react-router";
import { StatusBadge } from "@/components/StatusBadge";
import { formatDateTime, formatTimeRange } from "@/lib/format";
import type { CalendarEvent } from "../hooks";

/**
 * A scheduled task; opens the task. The car's color is only the left border (docs/frontend.md §6).
 * `withDate` shows the start date too (lists that span several days); `withCar` names the car.
 */
export function CalendarEventCard({
  event,
  withDate = false,
  withCar = true,
}: {
  event: CalendarEvent;
  withDate?: boolean;
  withCar?: boolean;
}) {
  const start = new Date(event.startAt);
  const end = addMinutes(start, event.durationMinutes);
  return (
    <Link
      to={`/tasks/${event.taskId}`}
      className="block rounded-xl border border-l-4 bg-surface px-3 py-2.5 transition-colors outline-none hover:border-primary/40 focus-visible:ring-[3px] focus-visible:ring-primary/40"
      style={event.project.colorHex ? { borderLeftColor: event.project.colorHex } : undefined}
    >
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0 font-medium break-words">{event.title}</span>
        <StatusBadge status={event.status} />
      </div>
      <p className="mt-1 flex flex-wrap gap-x-2 text-sm text-text-secondary">
        <time dateTime={event.startAt}>
          {withDate ? formatDateTime(event.startAt) : formatTimeRange(start, end)}
        </time>
        {withCar ? (
          <span className="min-w-0 truncate">
            · {event.project.brand} {event.project.model}
          </span>
        ) : null}
      </p>
    </Link>
  );
}
