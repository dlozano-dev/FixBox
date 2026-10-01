import { zodResolver } from "@hookform/resolvers/zod";
import { Trash2 } from "lucide-react";
import { useState } from "react";
import { useForm, type Path } from "react-hook-form";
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
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import {
  useAddTaskItem,
  useDeleteTaskItem,
  useUpdateTaskItem,
  type TaskItem,
  type TaskItemType,
} from "../hooks";
import {
  emptyItemForm,
  itemFormSchema,
  toItemForm,
  toItemInput,
  type ItemFormValues,
} from "../schemas";

const ITEM_TYPES: TaskItemType[] = ["PART", "TOOL"];

const SERVER_FIELD_MESSAGES: Partial<Record<Path<ItemFormValues>, string>> = {
  type: "tasks.validation.invalid",
  name: "tasks.validation.invalid",
  quantity: "tasks.validation.quantity",
  unitPrice: "tasks.validation.money",
  url: "tasks.validation.url",
  notes: "tasks.validation.tooLong",
};

/** What the sheet is doing: adding a part/tool, or editing an existing item. */
export type ItemSheetTarget =
  { mode: "add"; type: TaskItemType } | { mode: "edit"; item: TaskItem };

/**
 * Bottom sheet to add, edit or delete a part or tool. Mount it with a `key` per target so the form
 * starts from the right values.
 */
export function ItemSheet({
  taskId,
  target,
  onClose,
}: {
  taskId: string;
  target: ItemSheetTarget | null;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const addItem = useAddTaskItem(taskId);
  const updateItem = useUpdateTaskItem();
  const deleteItem = useDeleteTaskItem();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const editing = target?.mode === "edit" ? target.item : null;
  const form = useForm<ItemFormValues>({
    resolver: zodResolver(itemFormSchema),
    defaultValues: editing
      ? toItemForm(editing)
      : emptyItemForm(target?.mode === "add" ? target.type : "PART"),
  });
  const { errors } = form.formState;

  const save = editing ? updateItem : addItem;
  const pending = save.isPending || deleteItem.isPending;
  const failure = deleteItem.error ?? save.error;
  const showFormError =
    failure != null && !(failure instanceof ApiError && failure.code === "VALIDATION_ERROR");

  const submit = form.handleSubmit((values) => {
    const body = toItemInput(values);
    const options = {
      onSuccess: onClose,
      onError: (error: Error) => applyValidationErrors(error, form.setError, SERVER_FIELD_MESSAGES),
    };
    if (editing) updateItem.mutate({ itemId: editing.id, body }, options);
    else addItem.mutate(body, options);
  });

  const remove = () => {
    if (!editing) return;
    if (!confirmDelete) {
      setConfirmDelete(true);
      return;
    }
    deleteItem.mutate(editing.id, { onSuccess: onClose });
  };

  const typeKey = editing ? editing.type : target?.mode === "add" ? target.type : "PART";
  return (
    <Sheet open={target != null} onOpenChange={(open) => (open ? undefined : onClose())}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>
            {t(editing ? `tasks.items.editTitle.${typeKey}` : `tasks.items.addTitle.${typeKey}`)}
          </SheetTitle>
          <SheetDescription>{t("tasks.items.sheetDescription")}</SheetDescription>
        </SheetHeader>
        <form onSubmit={submit} noValidate className="space-y-4">
          {showFormError ? <FormAlert>{t(errorMessageKey(failure))}</FormAlert> : null}
          <FormField
            label={t("tasks.items.fields.name")}
            autoComplete="off"
            error={errors.name}
            {...form.register("name")}
          />
          <div className="grid grid-cols-2 gap-4">
            <FormField
              label={t("tasks.items.fields.quantity")}
              inputMode="decimal"
              error={errors.quantity}
              {...form.register("quantity")}
            />
            <FormField
              label={t("tasks.items.fields.unitPrice")}
              hint={t("common.optional")}
              inputMode="decimal"
              error={errors.unitPrice}
              {...form.register("unitPrice")}
            />
          </div>
          <FormField
            label={t("tasks.items.fields.url")}
            hint={t("common.optional")}
            type="url"
            inputMode="url"
            autoComplete="off"
            placeholder="https://"
            error={errors.url}
            {...form.register("url")}
          />
          <FieldShell
            label={t("tasks.items.fields.notes")}
            hint={t("common.optional")}
            error={errors.notes}
          >
            {(fieldProps) => <Textarea {...fieldProps} rows={2} {...form.register("notes")} />}
          </FieldShell>
          <div className="grid grid-cols-2 items-end gap-4">
            {editing ? (
              <FieldShell label={t("tasks.items.fields.type")} error={errors.type}>
                {(fieldProps) => (
                  <select {...fieldProps} {...form.register("type")} className={nativeSelectClass}>
                    {ITEM_TYPES.map((type) => (
                      <option key={type} value={type}>
                        {t(`tasks.items.type.${type}`)}
                      </option>
                    ))}
                  </select>
                )}
              </FieldShell>
            ) : null}
            <label className="flex min-h-11 cursor-pointer items-center gap-3 text-sm font-medium">
              <input
                type="checkbox"
                className="size-5 accent-primary"
                {...form.register("available")}
              />
              {t("tasks.items.fields.available")}
            </label>
          </div>
          <Button type="submit" className="w-full" disabled={pending}>
            {t(editing ? "tasks.items.save" : "tasks.items.add")}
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
              {t(confirmDelete ? "tasks.items.confirmDelete" : "tasks.items.delete")}
            </Button>
          ) : null}
        </form>
      </SheetContent>
    </Sheet>
  );
}
