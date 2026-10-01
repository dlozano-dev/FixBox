import { Trash2 } from "lucide-react";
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
import { errorMessageKey } from "@/lib/apiErrors";
import { useDeleteTask, type TaskDetail } from "../hooks";

/** Owner-only hard delete of a task with its items, after a confirmation. */
export function DeleteTaskDialog({ task, onDeleted }: { task: TaskDetail; onDeleted: () => void }) {
  const { t } = useTranslation();
  const deleteTask = useDeleteTask(task.id, task.projectId);

  return (
    <AlertDialog onOpenChange={(open) => (open ? deleteTask.reset() : undefined)}>
      <AlertDialogTrigger asChild>
        <Button variant="outline" className="w-full text-danger">
          <Trash2 aria-hidden />
          {t("tasks.delete.button")}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t("tasks.delete.title", { title: task.title })}</AlertDialogTitle>
          <AlertDialogDescription>{t("tasks.delete.description")}</AlertDialogDescription>
        </AlertDialogHeader>
        {deleteTask.isError ? <FormAlert>{t(errorMessageKey(deleteTask.error))}</FormAlert> : null}
        <AlertDialogFooter>
          <AlertDialogCancel>{t("common.cancel")}</AlertDialogCancel>
          {/* A plain button, so the dialog stays open while deleting and on errors. */}
          <Button
            variant="destructive"
            disabled={deleteTask.isPending}
            onClick={() => deleteTask.mutate(undefined, { onSuccess: onDeleted })}
          >
            {t("tasks.delete.confirm")}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
