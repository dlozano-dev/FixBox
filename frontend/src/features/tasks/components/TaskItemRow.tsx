import { Check, ExternalLink, Pencil } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Button } from "@/components/ui/button";
import { formatMoney, formatNumber } from "@/lib/format";
import { cn } from "@/lib/utils";
import type { TaskItem } from "../hooks";

/** One part or tool: availability checkbox, name, quantity, price, link, notes and an edit button. */
export function TaskItemRow({
  item,
  editable,
  onToggle,
  onEdit,
}: {
  item: TaskItem;
  editable: boolean;
  onToggle: (available: boolean) => void;
  onEdit: () => void;
}) {
  const { t } = useTranslation();
  const details = [
    item.quantity !== 1 || item.unitPrice != null
      ? t("tasks.items.quantity", { value: formatNumber(item.quantity) })
      : null,
    item.unitPrice != null ? t("tasks.items.each", { price: formatMoney(item.unitPrice) }) : null,
  ].filter(Boolean);

  return (
    <li className="flex items-start gap-1 py-1">
      <label className="relative flex size-11 shrink-0 cursor-pointer items-center justify-center has-disabled:cursor-default">
        <input
          type="checkbox"
          checked={item.available}
          disabled={!editable}
          onChange={(event) => onToggle(event.target.checked)}
          aria-label={t("tasks.items.availableLabel", { name: item.name })}
          className="peer absolute inset-0 cursor-pointer opacity-0 disabled:cursor-default"
        />
        <span
          aria-hidden
          className={cn(
            "flex size-6 items-center justify-center rounded-md border-2 transition-colors peer-focus-visible:ring-[3px] peer-focus-visible:ring-primary/40",
            item.available ? "border-success bg-success text-background" : "border-border",
          )}
        >
          {item.available ? <Check className="size-4" strokeWidth={3} /> : null}
        </span>
      </label>
      <div className="min-w-0 flex-1 py-2.5">
        <p
          className={cn(
            "font-medium break-words",
            item.available && "text-text-secondary line-through",
          )}
        >
          {item.name}
        </p>
        {details.length > 0 ? (
          <p className="text-sm text-text-secondary">{details.join(" · ")}</p>
        ) : null}
        {item.url ? (
          <a
            href={item.url}
            target="_blank"
            rel="noopener noreferrer"
            className="mt-1 inline-flex max-w-full items-center gap-1 text-sm text-primary underline-offset-4 hover:underline"
          >
            <ExternalLink className="size-3.5 shrink-0" aria-hidden />
            <span className="truncate">{hostOf(item.url)}</span>
          </a>
        ) : null}
        {item.notes ? (
          <p className="mt-1 text-sm whitespace-pre-line text-text-secondary">{item.notes}</p>
        ) : null}
      </div>
      {editable ? (
        <Button
          variant="ghost"
          size="icon"
          onClick={onEdit}
          aria-label={t("tasks.items.edit", { name: item.name })}
        >
          <Pencil aria-hidden />
        </Button>
      ) : null}
    </li>
  );
}

function hostOf(url: string): string {
  try {
    return new URL(url).host;
  } catch {
    return url;
  }
}
