import {
  addDays,
  addMonths,
  addWeeks,
  eachDayOfInterval,
  endOfMonth,
  endOfWeek,
  format,
  isValid,
  parse,
  startOfDay,
  startOfMonth,
  startOfWeek,
} from "date-fns";

// Local-time date math for the calendar screens (D-47). Labels are formatted with Intl in `lib/format`.

export type CalendarView = "month" | "week";

/** Weeks start on Monday in both languages (D-47). */
const WEEK = { weekStartsOn: 1 } as const;

const DAY_PARAM = /^\d{4}-\d{2}-\d{2}$/;

/** `?date=` value of a local day, e.g. "2026-10-05". Also the key of `groupByDay`. */
export function toDayKey(date: Date): string {
  return format(date, "yyyy-MM-dd");
}

/** The local day in `?date=`, or `today` when it is missing or invalid. */
export function parseDayParam(value: string | null, today: Date): Date {
  if (!value || !DAY_PARAM.test(value)) return startOfDay(today);
  const day = parse(value, "yyyy-MM-dd", today);
  return isValid(day) ? day : startOfDay(today);
}

export function parseViewParam(value: string | null): CalendarView {
  return value === "week" ? "week" : "month";
}

/**
 * Days shown by a view (whole weeks for a month, at most 42 days) and the `[from, to)` instants to
 * load; both stay within the API's 62-day limit.
 */
export function visibleRange(view: CalendarView, day: Date) {
  const first = view === "month" ? startOfWeek(startOfMonth(day), WEEK) : startOfWeek(day, WEEK);
  const last = view === "month" ? endOfWeek(endOfMonth(day), WEEK) : endOfWeek(day, WEEK);
  const days = eachDayOfInterval({ start: first, end: last });
  return { days, first, last, from: first, to: startOfDay(addDays(last, 1)) };
}

/** The same day one month/week earlier (`-1`) or later (`1`). */
export function shiftDay(view: CalendarView, day: Date, amount: number): Date {
  return view === "month" ? addMonths(day, amount) : addWeeks(day, amount);
}

/** Events by the local day they start on. Keeps the API order (start, then id). */
export function groupByDay<T extends { startAt: string }>(events: T[]): Map<string, T[]> {
  const byDay = new Map<string, T[]>();
  for (const event of events) {
    const key = toDayKey(new Date(event.startAt));
    byDay.set(key, [...(byDay.get(key) ?? []), event]);
  }
  return byDay;
}
