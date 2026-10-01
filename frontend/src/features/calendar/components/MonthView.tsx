import { isSameDay, isSameMonth } from "date-fns";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { formatDayLong, formatWeekdayShort } from "@/lib/format";
import { cn } from "@/lib/utils";
import { toDayKey } from "../dates";
import type { CalendarEvent } from "../hooks";

/** Events listed inside a day cell from `md`; phones show dots and the selected day's list below. */
const MAX_CELL_EVENTS = 2;
const MAX_DOTS = 3;

/** Whole weeks of a month. Tapping a day selects it; from `md` the cells also link to their tasks. */
export function MonthView({
  days,
  month,
  selected,
  today,
  byDay,
  onSelect,
}: {
  days: Date[];
  month: Date;
  selected: Date;
  today: Date;
  byDay: Map<string, CalendarEvent[]>;
  onSelect: (day: Date) => void;
}) {
  const { t } = useTranslation();
  return (
    <div>
      <div className="grid grid-cols-7 gap-1 pb-1 text-center text-xs font-medium text-text-secondary">
        {days.slice(0, 7).map((day) => (
          <span key={day.getDay()} aria-hidden>
            {formatWeekdayShort(day)}
          </span>
        ))}
      </div>
      <div className="grid grid-cols-7 gap-1">
        {days.map((day) => {
          const events = byDay.get(toDayKey(day)) ?? [];
          const isSelected = isSameDay(day, selected);
          const isToday = isSameDay(day, today);
          const hidden = events.length - MAX_CELL_EVENTS;
          return (
            <div
              key={toDayKey(day)}
              className={cn(
                "relative flex min-h-14 min-w-0 flex-col gap-1 rounded-lg border p-1 md:min-h-24",
                isSameMonth(day, month) ? "bg-surface" : "bg-transparent text-text-secondary",
                isSelected && "border-primary ring-1 ring-primary",
              )}
            >
              <button
                type="button"
                onClick={() => onSelect(day)}
                aria-pressed={isSelected}
                aria-current={isToday ? "date" : undefined}
                aria-label={t("calendar.dayLabel", {
                  date: formatDayLong(day),
                  count: events.length,
                })}
                className="absolute inset-0 cursor-pointer rounded-lg outline-none focus-visible:ring-[3px] focus-visible:ring-primary/40"
              />
              <span
                aria-hidden
                className={cn(
                  "pointer-events-none relative flex size-6 items-center justify-center self-center rounded-full text-sm md:self-start",
                  isToday && "bg-primary font-semibold text-primary-foreground",
                )}
              >
                {day.getDate()}
              </span>
              {events.length > 0 ? (
                <span
                  aria-hidden
                  className="pointer-events-none relative flex justify-center gap-0.5 md:hidden"
                >
                  {events.slice(0, MAX_DOTS).map((event) => (
                    <span
                      key={event.taskId}
                      className="size-1.5 rounded-full bg-primary"
                      style={
                        event.project.colorHex
                          ? { backgroundColor: event.project.colorHex }
                          : undefined
                      }
                    />
                  ))}
                </span>
              ) : null}
              <div className="relative hidden min-w-0 flex-col gap-0.5 md:flex">
                {events.slice(0, MAX_CELL_EVENTS).map((event) => (
                  <Link
                    key={event.taskId}
                    to={`/tasks/${event.taskId}`}
                    className="truncate rounded border-l-2 border-primary bg-primary/5 px-1 py-0.5 text-xs text-text hover:bg-primary/10"
                    style={
                      event.project.colorHex
                        ? { borderLeftColor: event.project.colorHex }
                        : undefined
                    }
                  >
                    {event.title}
                  </Link>
                ))}
                {hidden > 0 ? (
                  <span className="pointer-events-none px-1 text-xs text-text-secondary">
                    {t("calendar.more", { count: hidden })}
                  </span>
                ) : null}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
