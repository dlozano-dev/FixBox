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
