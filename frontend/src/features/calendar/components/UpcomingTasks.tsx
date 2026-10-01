import { addDays, startOfDay } from "date-fns";
import { CalendarDays } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { Button } from "@/components/ui/button";
import { useCalendar } from "../hooks";
import { CalendarEventCard } from "./CalendarEventCard";

/** Days ahead shown on the dashboard, today included (docs/product.md §5). */
const UPCOMING_DAYS = 14;

/** Dashboard list of the tasks scheduled from today on, over all my cars. */
export function UpcomingTasks() {
  const { t } = useTranslation();
  const from = startOfDay(new Date());
  const upcoming = useCalendar(from, addDays(from, UPCOMING_DAYS));

  return (
    <section aria-labelledby="upcoming-title" className="space-y-3">
      <div className="flex min-h-11 items-center justify-between gap-4">
        <h2 id="upcoming-title" className="text-lg font-semibold">
          {t("calendar.upcoming.title")}
        </h2>
        <Button asChild variant="ghost" size="sm">
          <Link to="/calendar">
            <CalendarDays aria-hidden />
            {t("calendar.upcoming.openCalendar")}
          </Link>
        </Button>
      </div>
      {upcoming.isPending ? (
        <div role="status" aria-live="polite" className="space-y-2">
          <span className="sr-only">{t("common.loading")}</span>
          {[0, 1].map((index) => (
            <div key={index} className="h-16 rounded-xl bg-border motion-safe:animate-pulse" />
          ))}
        </div>
      ) : upcoming.isError ? (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-2 rounded-xl border bg-surface px-3 py-2.5 text-sm"
        >
          <span className="text-text-secondary">{t("calendar.upcoming.error")}</span>
          <Button variant="outline" size="sm" onClick={() => void upcoming.refetch()}>
            {t("common.retry")}
          </Button>
        </div>
      ) : upcoming.data.length === 0 ? (
        <p className="rounded-xl border border-dashed px-3 py-2.5 text-sm text-text-secondary">
          {t("calendar.upcoming.empty", { count: UPCOMING_DAYS })}
        </p>
      ) : (
        <ul className="space-y-2">
          {upcoming.data.map((event) => (
            <li key={event.taskId}>
              <CalendarEventCard event={event} withDate />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
