import { isSameDay } from "date-fns";
import { useTranslation } from "react-i18next";
import { formatDayLong } from "@/lib/format";
import { cn } from "@/lib/utils";
import { toDayKey } from "../dates";
import type { CalendarEvent } from "../hooks";
import { CalendarEventCard } from "./CalendarEventCard";

/** Seven days as an agenda: each day with its tasks, or a quiet "nothing scheduled". */
export function WeekView({
  days,
  today,
  byDay,
  withCar,
}: {
  days: Date[];
  today: Date;
  byDay: Map<string, CalendarEvent[]>;
  withCar: boolean;
}) {
  const { t } = useTranslation();
  return (
    <ol className="space-y-4">
      {days.map((day) => {
        const events = byDay.get(toDayKey(day)) ?? [];
        const isToday = isSameDay(day, today);
        return (
          <li key={toDayKey(day)}>
            <h2
              aria-current={isToday ? "date" : undefined}
              className={cn(
                "mb-2 text-sm font-medium first-letter:uppercase",
                isToday ? "text-primary" : "text-text-secondary",
              )}
            >
              {formatDayLong(day)}
            </h2>
            {events.length ? (
              <ul className="space-y-2">
                {events.map((event) => (
                  <li key={event.taskId}>
                    <CalendarEventCard event={event} withCar={withCar} />
                  </li>
                ))}
              </ul>
            ) : (
              <p className="rounded-xl border border-dashed px-3 py-2.5 text-sm text-text-secondary">
                {t("calendar.emptyDay")}
              </p>
            )}
          </li>
        );
      })}
    </ol>
  );
}
