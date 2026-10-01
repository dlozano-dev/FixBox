import { zodResolver } from "@hookform/resolvers/zod";
import { Trash2 } from "lucide-react";
import { useState } from "react";
import { useForm, useWatch, type Path } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FieldShell, FormField, nativeSelectClass } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { Textarea } from "@/components/ui/textarea";
import { TASK_CATEGORIES } from "@/features/tasks/hooks";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import {
  useCreateExpense,
  useDeleteExpense,
  useExpenseTaskOptions,
  useUpdateExpense,
  type Expense,
} from "../hooks";
import {
  emptyExpenseForm,
  expenseFormSchema,
  toExpenseForm,
  toExpenseInput,
  type ExpenseFormValues,
} from "../schemas";

const SERVER_FIELD_MESSAGES: Partial<Record<Path<ExpenseFormValues>, string>> = {
  description: "expenses.validation.invalid",
  amount: "expenses.validation.amount",
  expenseDate: "expenses.validation.date",
  taskId: "expenses.validation.task",
  notes: "expenses.validation.tooLong",
};

/** What the sheet is doing: adding an expense, or editing an existing one. */
export type ExpenseSheetTarget = { mode: "add" } | { mode: "edit"; expense: Expense };

/**
 * Bottom sheet to add, edit or delete an expense (owner only). Mount it with a `key` per target so
 * the form starts from the right values.
 */
export function ExpenseSheet({
  projectId,
  target,
  onClose,
}: {
  projectId: string;
  target: ExpenseSheetTarget | null;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const createExpense = useCreateExpense(projectId);
  const updateExpense = useUpdateExpense(projectId);
  const deleteExpense = useDeleteExpense(projectId);
  const tasks = useExpenseTaskOptions(projectId, target != null);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const editing = target?.mode === "edit" ? target.expense : null;
  const form = useForm<ExpenseFormValues>({
    resolver: zodResolver(expenseFormSchema),
    defaultValues: editing ? toExpenseForm(editing) : emptyExpenseForm(),
  });
  const { errors } = form.formState;
  const taskId = useWatch({ control: form.control, name: "taskId" });

  const save = editing ? updateExpense : createExpense;
  const pending = save.isPending || deleteExpense.isPending;
  const failure = deleteExpense.error ?? save.error;
  const showFormError =
    failure != null && !(failure instanceof ApiError && failure.code === "VALIDATION_ERROR");

  const submit = form.handleSubmit((values) => {
    const body = toExpenseInput(values);
    const options = {
      onSuccess: onClose,
      onError: (error: Error) => applyValidationErrors(error, form.setError, SERVER_FIELD_MESSAGES),
    };
    if (editing) updateExpense.mutate({ expenseId: editing.id, body }, options);
    else createExpense.mutate(body, options);
  });

  const remove = () => {
    if (!editing) return;
    if (!confirmDelete) {
      setConfirmDelete(true);
      return;
    }
    deleteExpense.mutate(editing.id, { onSuccess: onClose });
  };

  // The linked task stays selectable even if it is not (yet) in the loaded list. The select is
  // controlled so the choice survives the options loading in.
  const taskList = tasks.data?.items ?? [];
  const linked = editing?.task;
  const linkedMissing = linked != null && !taskList.some((task) => task.id === linked.id);

  return (
    <Sheet open={target != null} onOpenChange={(open) => (open ? undefined : onClose())}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>
            {t(editing ? "expenses.sheet.editTitle" : "expenses.sheet.addTitle")}
          </SheetTitle>
          <SheetDescription>{t("expenses.sheet.description")}</SheetDescription>
        </SheetHeader>
        <form onSubmit={submit} noValidate className="space-y-4">
          {showFormError ? <FormAlert>{t(errorMessageKey(failure))}</FormAlert> : null}
          <FormField
            label={t("expenses.fields.description")}
            autoComplete="off"
            error={errors.description}
            {...form.register("description")}
          />
          <div className="grid grid-cols-2 gap-4">
            <FormField
              label={t("expenses.fields.amount")}
              inputMode="decimal"
              error={errors.amount}
              {...form.register("amount")}
            />
            <FormField
              label={t("expenses.fields.expenseDate")}
              type="date"
              error={errors.expenseDate}
              {...form.register("expenseDate")}
            />
          </div>
          <FieldShell
            label={t("expenses.fields.task")}
            hint={t("common.optional")}
            error={errors.taskId}
          >
            {(fieldProps) => (
              <select
                {...fieldProps}
                {...form.register("taskId")}
                value={taskId}
                className={nativeSelectClass}
              >
                <option value="">{t("expenses.fields.noTask")}</option>
                {linkedMissing ? <option value={linked.id}>{linked.title}</option> : null}
                {TASK_CATEGORIES.map((category) => {
                  const inCategory = taskList.filter((task) => task.category === category);
                  return inCategory.length ? (
                    <optgroup key={category} label={t(`tasks.category.${category}`)}>
                      {inCategory.map((task) => (
                        <option key={task.id} value={task.id}>
                          {task.title}
                        </option>
                      ))}
                    </optgroup>
                  ) : null;
                })}
              </select>
            )}
          </FieldShell>
          <FieldShell
            label={t("expenses.fields.notes")}
            hint={t("common.optional")}
            error={errors.notes}
          >
            {(fieldProps) => <Textarea {...fieldProps} rows={2} {...form.register("notes")} />}
          </FieldShell>
          <Button type="submit" className="w-full" disabled={pending}>
            {t(editing ? "expenses.sheet.save" : "expenses.sheet.add")}
          </Button>
          {editing ? (
            <Button
              type="button"
              variant="outline"
              className="w-full text-danger"
              disabled={pending}
              onClick={remove}
            >
              <Trash2 aria-hidden />
              {t(confirmDelete ? "expenses.sheet.confirmDelete" : "expenses.sheet.delete")}
            </Button>
          ) : null}
        </form>
      </SheetContent>
    </Sheet>
  );
}
