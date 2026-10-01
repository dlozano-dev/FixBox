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
