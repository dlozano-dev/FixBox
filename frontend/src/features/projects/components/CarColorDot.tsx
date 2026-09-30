/** The car's own color is only ever a small accent (docs/frontend.md §6). */
export function CarColorDot({ colorHex }: { colorHex?: string | null }) {
  if (!colorHex) return null;
  return (
    <span
      className="inline-block size-3 shrink-0 rounded-full border border-black/10 dark:border-white/20"
      style={{ backgroundColor: colorHex }}
      aria-hidden
    />
  );
}
