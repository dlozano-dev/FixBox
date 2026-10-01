import { ChevronRight, Receipt } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ErrorState } from "@/components/ErrorState";
import { Button } from "@/components/ui/button";
import { formatMoney, formatPlainDate } from "@/lib/format";
import { useExpenses, type Expense } from "../hooks";

/** Expenses of a car, newest first. The owner taps a row to edit it. */
export function ExpenseList({
  projectId,
  onEdit,
}: {
  projectId: string;
  /** Only for the owner; members get read-only rows. */
  onEdit?: (expense: Expense) => void;
}) {
  const { t } = useTranslation();
  const expenses = useExpenses(projectId);

  if (expenses.isPending) return <ListSkeleton />;
  if (expenses.isError)
    return (
      <ErrorState
        action={
          <Button variant="outline" onClick={() => void expenses.refetch()}>
            {t("common.retry")}
          </Button>
        }
      />
    );

  const items = expenses.data.pages.flatMap((page) => page.items);
  if (items.length === 0)
    return (
      <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed bg-surface px-6 py-10 text-center">
        <Receipt className="size-8 text-primary" strokeWidth={1.5} aria-hidden />
        <p className="max-w-sm text-text-secondary">{t("expenses.list.empty")}</p>
      </div>
    );

  return (
    <div className="space-y-4">
      <ul className="divide-y rounded-2xl border bg-surface">
        {items.map((expense) => (
          <li key={expense.id}>
            <ExpenseRow expense={expense} onEdit={onEdit} />
          </li>
        ))}
      </ul>
      {expenses.isFetchNextPageError ? (
        <p role="alert" className="text-center text-sm text-danger">
          {t("expenses.list.loadMoreError")}
        </p>
      ) : null}
      {expenses.hasNextPage ? (
        <Button
          variant="outline"
          className="w-full"
          disabled={expenses.isFetchingNextPage}
          onClick={() => void expenses.fetchNextPage()}
        >
          {t("expenses.list.loadMore")}
        </Button>
      ) : null}
    </div>
  );
}

function ExpenseRow({
  expense,
  onEdit,
}: {
  expense: Expense;
  onEdit?: (expense: Expense) => void;
}) {
  const { t } = useTranslation();
  const body = (
    <>
      <div className="min-w-0 flex-1">
        <p className="font-medium break-words">{expense.description}</p>
        <p className="mt-0.5 text-sm text-text-secondary">{formatPlainDate(expense.expenseDate)}</p>
        {expense.notes ? (
          <p className="mt-1 text-sm whitespace-pre-line text-text-secondary">{expense.notes}</p>
        ) : null}
      </div>
      <span className="shrink-0 font-semibold tabular-nums">{formatMoney(expense.amount)}</span>
    </>
  );
  return (
    <div className="p-4">
      {onEdit ? (
        <button
          type="button"
          aria-label={t("expenses.list.edit", { description: expense.description })}
          onClick={() => onEdit(expense)}
          className="-m-2 flex w-[calc(100%+1rem)] cursor-pointer items-start gap-3 rounded-xl p-2 text-left transition-colors hover:bg-primary/5"
        >
          {body}
        </button>
      ) : (
        <div className="flex items-start gap-3">{body}</div>
      )}
      {expense.task ? (
        <Link
          to={`/tasks/${expense.task.id}`}
          className="mt-2 inline-flex min-h-11 max-w-full items-center gap-1 text-sm font-medium text-primary hover:underline"
        >
          <span className="truncate">{expense.task.title}</span>
          <ChevronRight className="size-4 shrink-0" aria-hidden />
        </Link>
      ) : null}
    </div>
  );
}

function ListSkeleton() {
  const { t } = useTranslation();
  return (
    <div role="status" aria-live="polite" className="space-y-3">
      <span className="sr-only">{t("common.loading")}</span>
      {[0, 1, 2].map((key) => (
        <div key={key} className="h-20 rounded-2xl bg-border motion-safe:animate-pulse" />
      ))}
    </div>
  );
}
