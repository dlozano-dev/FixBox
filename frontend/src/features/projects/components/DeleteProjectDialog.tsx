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
import { useDeleteProject } from "../hooks";

/** Hard delete of the car and everything in it, after an explicit confirmation. */
export function DeleteProjectDialog({
  projectId,
  name,
  onDeleted,
}: {
  projectId: string;
  name: string;
  onDeleted: () => void;
}) {
  const { t } = useTranslation();
  const deleteProject = useDeleteProject(projectId);

  return (
    <AlertDialog onOpenChange={(open) => (open ? deleteProject.reset() : undefined)}>
      <AlertDialogTrigger asChild>
        <Button variant="outline" className="w-full text-danger">
          <Trash2 aria-hidden />
          {t("projects.delete.button")}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t("projects.delete.title", { name })}</AlertDialogTitle>
          <AlertDialogDescription>{t("projects.delete.description")}</AlertDialogDescription>
        </AlertDialogHeader>
        {deleteProject.isError ? (
          <FormAlert>{t(errorMessageKey(deleteProject.error))}</FormAlert>
        ) : null}
        <AlertDialogFooter>
          <AlertDialogCancel>{t("common.cancel")}</AlertDialogCancel>
          {/* A plain button, so the dialog stays open while deleting and on errors. */}
          <Button
            variant="destructive"
            disabled={deleteProject.isPending}
            onClick={() => deleteProject.mutate(undefined, { onSuccess: onDeleted })}
          >
            {t("projects.delete.confirm")}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
