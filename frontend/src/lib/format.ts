import i18n from "@/i18n";

// Numbers and EUR amounts in the active UI language (docs/frontend.md §8).

export function formatMoney(amount: number): string {
  return new Intl.NumberFormat(i18n.resolvedLanguage, {
    style: "currency",
    currency: "EUR",
  }).format(amount);
}

export function formatNumber(value: number): string {
  return new Intl.NumberFormat(i18n.resolvedLanguage).format(value);
}

/** An ISO instant as a short date + time in the browser's timezone, e.g. "Sat, Oct 4, 10:00". */
export function formatDateTime(instant: string): string {
  return new Intl.DateTimeFormat(i18n.resolvedLanguage, {
    weekday: "short",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(instant));
}

/** An ISO instant as a date in the browser's timezone, e.g. "Oct 8, 2026". */
export function formatDate(instant: string): string {
  return dateFormat({ month: "short", day: "numeric", year: "numeric" }).format(new Date(instant));
}

function dateFormat(options: Intl.DateTimeFormatOptions) {
  return new Intl.DateTimeFormat(i18n.resolvedLanguage, options);
}

/** Start–end times of an event, e.g. "10:00 – 12:00". */
export function formatTimeRange(start: Date, end: Date): string {
  return dateFormat({ hour: "2-digit", minute: "2-digit" }).formatRange(start, end);
}

/** e.g. "October 2026". */
export function formatMonthYear(date: Date): string {
  return dateFormat({ month: "long", year: "numeric" }).format(date);
}

/** First and last day of a range, e.g. "Sep 28 – Oct 4, 2026". */
export function formatDayRange(first: Date, last: Date): string {
  return dateFormat({ month: "short", day: "numeric", year: "numeric" }).formatRange(first, last);
}

/** e.g. "Mon". */
export function formatWeekdayShort(date: Date): string {
  return dateFormat({ weekday: "short" }).format(date);
}

/** e.g. "Monday, October 5". */
export function formatDayLong(date: Date): string {
  return dateFormat({ weekday: "long", month: "long", day: "numeric" }).format(date);
}

/** A calendar date (`YYYY-MM-DD`, no timezone) as e.g. "Oct 8, 2026". */
export function formatPlainDate(date: string): string {
  const [year, month, day] = date.split("-").map(Number);
  return dateFormat({ month: "short", day: "numeric", year: "numeric" }).format(
    new Date(year!, month! - 1, day!),
  );
}
