import { CalendarClock, CalendarX, CheckCircle2, Play, Square } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { FormAlert } from "@/components/FormAlert";
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";
import { errorMessageKey } from "@/lib/apiErrors";
import {
  useTaskTransition,
  useUnscheduleTask,
  type TaskAction,
  type TaskDetail,
  type TaskTransition,
} from "../hooks";
import { ScheduleSheet } from "./ScheduleSheet";

const WORKFLOW_ACTIONS: TaskAction[] = ["SCHEDULE", "UNSCHEDULE", "START", "STOP", "COMPLETE"];

/**
 * Workflow buttons, only those in `allowedActions` (D-46): Schedule (Reschedule when scheduled),
 * Unschedule, Start, Stop, and Complete after a confirmation because it can't be undone.
 */
export function TaskActions({ task }: { task: TaskDetail }) {
  const { t } = useTranslation();
  const toast = useToast();
  const unschedule = useUnscheduleTask(task.id);
  const transition = useTaskTransition(task.id);
  const [scheduleOpen, setScheduleOpen] = useState(false);
  const [sheetKey, setSheetKey] = useState(0);
  const can = (action: TaskAction) => task.allowedActions.includes(action);
  const pending = unschedule.isPending || transition.isPending;

  if (!WORKFLOW_ACTIONS.some(can)) return null;

  const fail = (key: string) => (error: Error) => toast(`${t(key)} ${t(errorMessageKey(error))}`);
  const run = (action: Exclude<TaskTransition, "complete">) =>
    transition.mutate(action, { onError: fail(`tasks.actions.error.${action}`) });
  const openSchedule = () => {
    setSheetKey((key) => key + 1);
    setScheduleOpen(true);
  };

  return (
    <section aria-label={t("tasks.actions.title")} className="grid grid-cols-2 gap-3">
      {can("START") ? (
        <Button className="h-11" disabled={pending} onClick={() => run("start")}>
          <Play aria-hidden />
          {t("tasks.actions.start")}
        </Button>
      ) : null}
      {can("STOP") ? (
        <Button variant="outline" className="h-11" disabled={pending} onClick={() => run("stop")}>
          <Square aria-hidden />
          {t("tasks.actions.stop")}
        </Button>
      ) : null}
      {can("COMPLETE") ? <CompleteDialog task={task} disabled={pending} /> : null}
      {can("SCHEDULE") ? (
        <Button variant="outline" className="h-11" disabled={pending} onClick={openSchedule}>
          <CalendarClock aria-hidden />
          {t(task.status === "SCHEDULED" ? "tasks.actions.reschedule" : "tasks.actions.schedule")}
        </Button>
      ) : null}
      {can("UNSCHEDULE") ? (
        <Button
          variant="outline"
          className="h-11"
          disabled={pending}
          onClick={() =>
            unschedule.mutate(undefined, { onError: fail("tasks.actions.error.unschedule") })
          }
        >
          <CalendarX aria-hidden />
          {t("tasks.actions.unschedule")}
        </Button>
      ) : null}
      <ScheduleSheet
        key={sheetKey}
        task={task}
        open={scheduleOpen}
        onClose={() => setScheduleOpen(false)}
      />
    </section>
  );
}

function CompleteDialog({ task, disabled }: { task: TaskDetail; disabled: boolean }) {
  const { t } = useTranslation();
  const transition = useTaskTransition(task.id);

  return (
    <AlertDialog onOpenChange={(open) => (open ? transition.reset() : undefined)}>
      <AlertDialogTrigger asChild>
        <Button className="h-11" disabled={disabled}>
          <CheckCircle2 aria-hidden />
          {t("tasks.actions.complete")}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t("tasks.complete.title", { title: task.title })}</AlertDialogTitle>
          <AlertDialogDescription>{t("tasks.complete.description")}</AlertDialogDescription>
        </AlertDialogHeader>
        {transition.isError ? <FormAlert>{t(errorMessageKey(transition.error))}</FormAlert> : null}
        <AlertDialogFooter>
          <AlertDialogCancel>{t("common.cancel")}</AlertDialogCancel>
          {/* A plain button, so the dialog stays open while completing and on errors. */}
          <Button disabled={transition.isPending} onClick={() => transition.mutate("complete")}>
            {t("tasks.complete.confirm")}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
