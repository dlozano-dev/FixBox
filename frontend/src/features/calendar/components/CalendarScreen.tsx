import { startOfDay } from "date-fns";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { useTranslation } from "react-i18next";
import { useSearchParams } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/button";
import { formatDayLong, formatDayRange, formatMonthYear } from "@/lib/format";
import { cn } from "@/lib/utils";
import {
  groupByDay,
  parseDayParam,
  parseViewParam,
  shiftDay,
  toDayKey,
  visibleRange,
  type CalendarView,
} from "../dates";
import { useCalendar } from "../hooks";
import { CalendarEventCard } from "./CalendarEventCard";
import { MonthView } from "./MonthView";
import { WeekView } from "./WeekView";

const VIEWS: CalendarView[] = ["month", "week"];

/**
 * Month/week calendar of every car, or of one car with `projectId`. The view and the selected day
 * live in `?view=` and `?date=` so they survive reloads and back navigation.
 */
export function CalendarScreen({ projectId }: { projectId?: string }) {
  const { t } = useTranslation();
  const [searchParams, setSearchParams] = useSearchParams();
  const today = startOfDay(new Date());
  const view = parseViewParam(searchParams.get("view"));
  const selected = parseDayParam(searchParams.get("date"), today);
  const range = visibleRange(view, selected);
  const calendar = useCalendar(range.from, range.to, projectId);
  const byDay = groupByDay(calendar.data ?? []);

  const update = (next: { view?: CalendarView; day?: Date }) =>
    setSearchParams(
      (params) => {
        params.set("view", next.view ?? view);
        params.set("date", toDayKey(next.day ?? selected));
        return params;
      },
      { replace: true },
    );

  const label =
    view === "month" ? formatMonthYear(selected) : formatDayRange(range.first, range.last);
  const selectedEvents = byDay.get(toDayKey(selected)) ?? [];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex min-w-0 flex-1 items-center gap-1">
          <Button
            variant="ghost"
            size="icon"
            onClick={() => update({ day: shiftDay(view, selected, -1) })}
            aria-label={t(`calendar.previous.${view}`)}
          >
            <ChevronLeft aria-hidden />
          </Button>
          <h2
            className="min-w-0 flex-1 text-center font-semibold first-letter:uppercase"
            aria-live="polite"
          >
            {label}
          </h2>
          <Button
            variant="ghost"
            size="icon"
            onClick={() => update({ day: shiftDay(view, selected, 1) })}
            aria-label={t(`calendar.next.${view}`)}
          >
            <ChevronRight aria-hidden />
          </Button>
        </div>
        <div className="flex w-full items-center justify-between gap-2 sm:w-auto">
          <Button variant="outline" size="sm" onClick={() => update({ day: today })}>
            {t("calendar.today")}
          </Button>
          <div
            role="group"
            aria-label={t("calendar.view.label")}
            className="flex rounded-xl border bg-surface p-0.5"
          >
            {VIEWS.map((value) => (
              <button
                key={value}
                type="button"
                aria-pressed={value === view}
                onClick={() => update({ view: value })}
                className={cn(
                  "min-h-9 cursor-pointer rounded-lg px-3 text-sm font-medium transition-colors",
                  value === view
                    ? "bg-primary/10 text-primary"
                    : "text-text-secondary hover:text-text",
                )}
              >
                {t(`calendar.view.${value}`)}
              </button>
            ))}
          </div>
        </div>
      </div>

      {calendar.isPending ? (
        <CalendarSkeleton />
      ) : calendar.isError ? (
        <ErrorState
          action={
            <Button variant="outline" onClick={() => void calendar.refetch()}>
              {t("common.retry")}
            </Button>
          }
        />
      ) : (
        <div className={cn("space-y-6", calendar.isPlaceholderData && "opacity-60")}>
          {view === "month" ? (
            <>
              <MonthView
                days={range.days}
                month={selected}
                selected={selected}
                today={today}
                byDay={byDay}
                onSelect={(day) => update({ day })}
              />
              <section aria-labelledby="selected-day">
                <h2
                  id="selected-day"
                  className="mb-2 text-sm font-medium text-text-secondary first-letter:uppercase"
                >
                  {formatDayLong(selected)}
                </h2>
                {selectedEvents.length ? (
                  <ul className="space-y-2">
                    {selectedEvents.map((event) => (
                      <li key={event.taskId}>
                        <CalendarEventCard event={event} withCar={!projectId} />
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="rounded-xl border border-dashed px-3 py-2.5 text-sm text-text-secondary">
                    {t("calendar.emptyDay")}
                  </p>
                )}
              </section>
            </>
          ) : (
            <WeekView days={range.days} today={today} byDay={byDay} withCar={!projectId} />
          )}
        </div>
      )}
    </div>
  );
}

function CalendarSkeleton() {
  const { t } = useTranslation();
  return (
    <div role="status" aria-live="polite" className="space-y-4">
      <span className="sr-only">{t("common.loading")}</span>
      <div className="h-72 rounded-2xl bg-border motion-safe:animate-pulse md:h-[32rem]" />
      <div className="h-16 rounded-xl bg-border motion-safe:animate-pulse" />
    </div>
  );
}
