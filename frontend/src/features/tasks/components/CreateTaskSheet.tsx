import { zodResolver } from "@hookform/resolvers/zod";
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
import { useCreateTask, type TaskCategory } from "../hooks";
import {
  emptyTaskForm,
  TASK_PRIORITIES,
  taskFormSchema,
  toTaskInput,
  type TaskFormValues,
} from "../schemas";

/** i18n key shown on a field when the backend rejects it (VALIDATION_ERROR details). */
const SERVER_FIELD_MESSAGES: Partial<Record<Path<TaskFormValues>, string>> = {
  title: "tasks.validation.invalid",
  priority: "tasks.validation.invalid",
  description: "tasks.validation.tooLong",
  estimatedDurationMinutes: "tasks.validation.estimate",
};

/** Bottom sheet that adds a task to the selected category; the task goes to the end of the list. */
export function CreateTaskSheet({
  projectId,
  category,
  open,
  onOpenChange,
}: {
  projectId: string;
  category: TaskCategory;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { t } = useTranslation();
  const createTask = useCreateTask(projectId);
  const form = useForm<TaskFormValues>({
    resolver: zodResolver(taskFormSchema),
    defaultValues: emptyTaskForm,
  });
  const { errors } = form.formState;

  const changeOpen = (next: boolean) => {
    if (!next) {
      form.reset(emptyTaskForm);
      createTask.reset();
    }
    onOpenChange(next);
  };

  const submit = form.handleSubmit((values) =>
    createTask.mutate(toTaskInput(values, category), {
      onSuccess: () => changeOpen(false),
      onError: (failure) => applyValidationErrors(failure, form.setError, SERVER_FIELD_MESSAGES),
    }),
  );
  const error = createTask.error;
  const showFormError =
    error != null && !(error instanceof ApiError && error.code === "VALIDATION_ERROR");

  return (
    <Sheet open={open} onOpenChange={changeOpen}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>{t("tasks.create.title")}</SheetTitle>
          <SheetDescription>
            {t("tasks.create.description", { category: t(`tasks.category.${category}`) })}
          </SheetDescription>
        </SheetHeader>
        <form onSubmit={submit} noValidate className="space-y-4">
          {showFormError ? <FormAlert>{t(errorMessageKey(error))}</FormAlert> : null}
          <FormField
            label={t("tasks.fields.title")}
            placeholder={t("tasks.placeholders.title")}
            autoComplete="off"
            error={errors.title}
            {...form.register("title")}
          />
          <div className="grid grid-cols-2 gap-4">
            <FieldShell label={t("tasks.fields.priority")} error={errors.priority}>
              {(fieldProps) => (
                <select
                  {...fieldProps}
                  {...form.register("priority")}
                  className={nativeSelectClass}
                >
                  {TASK_PRIORITIES.map((priority) => (
                    <option key={priority} value={priority}>
                      {t(`tasks.priority.${priority}`)}
                    </option>
                  ))}
                </select>
              )}
            </FieldShell>
            <FormField
              label={t("tasks.fields.estimate")}
              hint={t("common.optional")}
              inputMode="numeric"
              error={errors.estimatedDurationMinutes}
              {...form.register("estimatedDurationMinutes")}
            />
          </div>
          <FieldShell
            label={t("tasks.fields.description")}
            hint={t("common.optional")}
            error={errors.description}
          >
            {(fieldProps) => (
              <Textarea {...fieldProps} rows={3} {...form.register("description")} />
            )}
          </FieldShell>
          <Button type="submit" className="w-full" disabled={createTask.isPending}>
            {t("tasks.create.submit")}
          </Button>
        </form>
      </SheetContent>
    </Sheet>
  );
}
