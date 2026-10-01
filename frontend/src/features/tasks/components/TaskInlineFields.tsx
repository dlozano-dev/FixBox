import { zodResolver } from "@hookform/resolvers/zod";
import { Check, Loader2 } from "lucide-react";
import { useEffect, useRef } from "react";
import { useForm, type Path } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FieldShell, FormField, nativeSelectClass } from "@/components/FormField";
import { Textarea } from "@/components/ui/textarea";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import { cn } from "@/lib/utils";
import { TASK_CATEGORIES, useUpdateTask, type TaskDetail } from "../hooks";
import {
  TASK_PRIORITIES,
  taskEditSchema,
  toTaskEditForm,
  toTaskInput,
  type TaskEditValues,
} from "../schemas";

/** Debounce of inline edits (frontend.md §5). */
export const AUTOSAVE_DELAY_MS = 600;

const SERVER_FIELD_MESSAGES: Partial<Record<Path<TaskEditValues>, string>> = {
  title: "tasks.validation.invalid",
  priority: "tasks.validation.invalid",
  category: "tasks.validation.invalid",
  description: "tasks.validation.tooLong",
  estimatedDurationMinutes: "tasks.validation.estimate",
};

/**
 * Title, category, priority, estimate and description, saved 600 ms after the last change. A failed
 * save shows an error and keeps what was typed. Read-only without the EDIT action (completed task).
 * Mount it with `key={task.id}`: later server data doesn't overwrite what the user is typing.
 */
export function TaskInlineFields({ task }: { task: TaskDetail }) {
  const { t } = useTranslation();
  const canEdit = task.allowedActions.includes("EDIT");
  const updateTask = useUpdateTask(task.id);
  const form = useForm<TaskEditValues>({
    resolver: zodResolver(taskEditSchema),
    defaultValues: toTaskEditForm(task),
    mode: "onChange",
  });
  const { errors } = form.formState;
  const lastSaved = useRef(JSON.stringify(toTaskInput(toTaskEditForm(task), task.category)));

  const { mutate } = updateTask;

  useEffect(() => {
    const save = () =>
      void form.handleSubmit((values) => {
        const input = toTaskInput(values, values.category);
        const serialized = JSON.stringify(input);
        if (serialized === lastSaved.current) return;
        mutate(input, {
          onSuccess: () => {
            lastSaved.current = serialized;
          },
          onError: (failure) =>
            applyValidationErrors(failure, form.setError, SERVER_FIELD_MESSAGES),
        });
      })();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const unsubscribe = form.subscribe({
      formState: { values: true },
      callback: ({ name }) => {
        if (!name) return;
        clearTimeout(timer);
        timer = setTimeout(() => {
          timer = undefined;
          save();
        }, AUTOSAVE_DELAY_MS);
      },
    });
    return () => {
      unsubscribe();
      // Leaving the page within the debounce still saves the last change.
      if (timer !== undefined) {
        clearTimeout(timer);
        save();
      }
    };
  }, [form, mutate]);

  const error = updateTask.error;
  const showFormError =
    error != null && !(error instanceof ApiError && error.code === "VALIDATION_ERROR");

  return (
    <section aria-label={t("tasks.detail.details")} className="space-y-4">
      <fieldset disabled={!canEdit} className="space-y-4">
        <FormField
          label={t("tasks.fields.title")}
          autoComplete="off"
          className="text-lg font-semibold"
          error={errors.title}
          {...form.register("title")}
        />
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3">
          <FieldShell label={t("tasks.fields.category")} error={errors.category}>
            {(fieldProps) => (
              <select {...fieldProps} {...form.register("category")} className={nativeSelectClass}>
                {TASK_CATEGORIES.map((category) => (
                  <option key={category} value={category}>
                    {t(`tasks.category.${category}`)}
                  </option>
                ))}
              </select>
            )}
          </FieldShell>
          <FieldShell label={t("tasks.fields.priority")} error={errors.priority}>
            {(fieldProps) => (
              <select {...fieldProps} {...form.register("priority")} className={nativeSelectClass}>
                {TASK_PRIORITIES.map((priority) => (
                  <option key={priority} value={priority}>
                    {t(`tasks.priority.${priority}`)}
                  </option>
                ))}
              </select>
            )}
          </FieldShell>
          <div className="col-span-2 sm:col-span-1">
            <FormField
              label={t("tasks.fields.estimate")}
              inputMode="numeric"
              error={errors.estimatedDurationMinutes}
              {...form.register("estimatedDurationMinutes")}
            />
          </div>
        </div>
        <FieldShell label={t("tasks.fields.description")} error={errors.description}>
          {(fieldProps) => (
            <Textarea
              {...fieldProps}
              rows={4}
              placeholder={canEdit ? t("tasks.placeholders.description") : undefined}
              {...form.register("description")}
            />
          )}
        </FieldShell>
      </fieldset>
      {canEdit ? <SaveState pending={updateTask.isPending} saved={updateTask.isSuccess} /> : null}
      {showFormError ? (
        <FormAlert>
          <p>{t("tasks.detail.saveError")}</p>
          <p>{t(errorMessageKey(error))}</p>
        </FormAlert>
      ) : null}
    </section>
  );
}

function SaveState({ pending, saved }: { pending: boolean; saved: boolean }) {
  const { t } = useTranslation();
  return (
    <p
      role="status"
      aria-live="polite"
      className={cn(
        "flex min-h-5 items-center gap-1.5 text-sm text-text-secondary",
        !pending && !saved && "invisible",
      )}
    >
      {pending ? (
        <>
          <Loader2 className="size-4 motion-safe:animate-spin" aria-hidden />
          {t("tasks.detail.saving")}
        </>
      ) : saved ? (
        <>
          <Check className="size-4 text-success" aria-hidden />
          {t("tasks.detail.saved")}
        </>
      ) : null}
    </p>
  );
}
