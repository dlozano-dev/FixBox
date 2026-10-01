import type { ReactNode } from "react";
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

/** Remove member, leave car, revoke link: confirm first, stay open while pending and on errors. */
export function ConfirmDialog({
  trigger,
  title,
  description,
  confirmLabel,
  isPending,
  error,
  onOpen,
  onConfirm,
}: {
  trigger: ReactNode;
  title: string;
  description: string;
  confirmLabel: string;
  isPending: boolean;
  error: unknown;
  /** Called when the dialog opens, e.g. to reset a previous error. */
  onOpen: () => void;
  onConfirm: () => void;
}) {
  const { t } = useTranslation();
  return (
    <AlertDialog onOpenChange={(open) => (open ? onOpen() : undefined)}>
      <AlertDialogTrigger asChild>{trigger}</AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{title}</AlertDialogTitle>
          <AlertDialogDescription>{description}</AlertDialogDescription>
        </AlertDialogHeader>
        {error ? <FormAlert>{t(errorMessageKey(error))}</FormAlert> : null}
        <AlertDialogFooter>
          <AlertDialogCancel>{t("common.cancel")}</AlertDialogCancel>
          <Button variant="destructive" disabled={isPending} onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
