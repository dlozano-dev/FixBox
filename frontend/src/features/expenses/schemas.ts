import { z } from "zod";
import type { Expense, ExpenseInput } from "./hooks";

// Mirrors the backend expense rules (docs/api.md §10, D-58) for UX only. Messages are i18n keys.
// Amounts accept a comma, e.g. "12,50".
const money = /^\d{1,10}([.,]\d{1,2})?$/;

export const expenseFormSchema = z.object({
  description: z
    .string()
    .trim()
    .min(1, "expenses.validation.required")
    .max(200, "expenses.validation.tooLong"),
  amount: z.string().trim().regex(money, "expenses.validation.amount"),
  expenseDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "expenses.validation.date"),
  taskId: z.string(),
  notes: z.string().trim().max(5000, "expenses.validation.tooLong"),
});

export type ExpenseFormValues = z.input<typeof expenseFormSchema>;

const pad = (value: number) => value.toString().padStart(2, "0");

/** Today in the browser's timezone as `YYYY-MM-DD`. */
export function todayIso(now: Date = new Date()): string {
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

export function emptyExpenseForm(now: Date = new Date()): ExpenseFormValues {
  return { description: "", amount: "", expenseDate: todayIso(now), taskId: "", notes: "" };
}

export function toExpenseForm(expense: Expense): ExpenseFormValues {
  return {
    description: expense.description,
    amount: expense.amount.toFixed(2),
    expenseDate: expense.expenseDate,
    taskId: expense.task?.id ?? "",
    notes: expense.notes ?? "",
  };
}

export function toExpenseInput(values: ExpenseFormValues): ExpenseInput {
  return {
    description: values.description.trim(),
    amount: Number(values.amount.trim().replace(",", ".")),
    expenseDate: values.expenseDate,
    taskId: values.taskId || null,
    notes: values.notes.trim() || null,
  };
}
