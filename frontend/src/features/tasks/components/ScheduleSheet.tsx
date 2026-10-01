import { zodResolver } from "@hookform/resolvers/zod";
import { useForm, type Path } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FormField } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import { useScheduleTask, type TaskDetail } from "../hooks";
import {
  MAX_SCHEDULE_MINUTES,
  MIN_SCHEDULE_MINUTES,
  scheduleFormSchema,
  toScheduleForm,
  toScheduleRequest,
  type ScheduleFormValues,
} from "../schemas";

const SERVER_FIELD_MESSAGES: Partial<Record<Path<ScheduleFormValues>, string>> = {
  durationMinutes: "tasks.validation.duration",
};

/**
 * Bottom sheet to schedule or reschedule a task: date, start time (local) and duration. Mount it
 * with a `key` per opening so the form starts from the current schedule.
 */
export function ScheduleSheet({
  task,
  open,
  onClose,
}: {
  task: TaskDetail;
  open: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const schedule = useScheduleTask(task.id);
  const rescheduling = task.status === "SCHEDULED";
  const form = useForm<ScheduleFormValues>({
    resolver: zodResolver(scheduleFormSchema),
    defaultValues: toScheduleForm(task),
  });
  const { errors } = form.formState;
  const failure = schedule.error;
  const showFormError =
    failure != null && !(failure instanceof ApiError && failure.code === "VALIDATION_ERROR");

  const submit = form.handleSubmit((values) =>
    schedule.mutate(toScheduleRequest(values), {
      onSuccess: onClose,
      onError: (error) => applyValidationErrors(error, form.setError, SERVER_FIELD_MESSAGES),
    }),
  );

  return (
    <Sheet open={open} onOpenChange={(next) => (next ? undefined : onClose())}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>
            {t(rescheduling ? "tasks.schedule.rescheduleTitle" : "tasks.schedule.title")}
          </SheetTitle>
          <SheetDescription>{t("tasks.schedule.description")}</SheetDescription>
        </SheetHeader>
        <form onSubmit={submit} noValidate className="space-y-4">
          {showFormError ? <FormAlert>{t(errorMessageKey(failure))}</FormAlert> : null}
          <div className="grid grid-cols-2 gap-4">
            <FormField
              label={t("tasks.schedule.fields.date")}
              type="date"
              error={errors.date}
              {...form.register("date")}
            />
            <FormField
              label={t("tasks.schedule.fields.time")}
              type="time"
              error={errors.time}
              {...form.register("time")}
            />
          </div>
          <FormField
            label={t("tasks.schedule.fields.duration")}
            hint={t("tasks.schedule.durationHint", {
              min: MIN_SCHEDULE_MINUTES,
              max: MAX_SCHEDULE_MINUTES,
            })}
            inputMode="numeric"
            autoComplete="off"
            error={errors.durationMinutes}
            {...form.register("durationMinutes")}
          />
          <Button type="submit" className="w-full" disabled={schedule.isPending}>
            {t(rescheduling ? "tasks.schedule.saveReschedule" : "tasks.schedule.save")}
          </Button>
        </form>
      </SheetContent>
    </Sheet>
  );
}
