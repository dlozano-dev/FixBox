import type { UseMutationResult } from "@tanstack/react-query";
import { ImagePlus, Trash2 } from "lucide-react";
import { type KeyboardEvent, useEffect, useId, useState } from "react";
import { useTranslation } from "react-i18next";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/features/members/components/ConfirmDialog";
import type { ImageUpload } from "../hooks";
import { ImageCropSheet } from "./ImageCropSheet";

/**
 * "Upload/Change" (file picker → crop sheet) and "Remove" (confirmed) buttons for one image slot.
 * The caller shows the current image.
 */
export function ImageUploadControls({
  title,
  aspect,
  round,
  hasImage,
  upload,
  remove,
}: {
  /** Names the slot in the sheet title, button labels and the remove dialog. */
  title: string;
  aspect: number;
  round?: boolean;
  hasImage: boolean;
  upload: UseMutationResult<unknown, Error, ImageUpload>;
  remove: UseMutationResult<unknown, Error, void>;
}) {
  const { t } = useTranslation();
  const inputId = useId();
  const [src, setSrc] = useState<string | null>(null);
  const [pickCount, setPickCount] = useState(0);
  const [removeOpen, setRemoveOpen] = useState(false);

  useEffect(() => (src ? () => URL.revokeObjectURL(src) : undefined), [src]);

  return (
    <div className="flex flex-wrap gap-2">
      <input
        id={inputId}
        type="file"
        accept="image/*"
        className="sr-only"
        tabIndex={-1}
        onChange={(event) => {
          const file = event.target.files?.[0];
          event.target.value = "";
          if (!file) return;
          setSrc(URL.createObjectURL(file));
          setPickCount((count) => count + 1);
        }}
      />
      <Button asChild variant="outline" size="sm" className="h-11 sm:h-9">
        <label htmlFor={inputId} tabIndex={0} onKeyDown={(event) => clickOnEnter(event)}>
          <ImagePlus aria-hidden />
          {t(hasImage ? "images.change" : "images.upload")}
          <span className="sr-only">: {title}</span>
        </label>
      </Button>
      {hasImage ? (
        <ConfirmDialog
          open={removeOpen}
          onOpenChange={setRemoveOpen}
          trigger={
            <Button variant="ghost" size="sm" className="h-11 text-danger sm:h-9">
              <Trash2 aria-hidden />
              {t("images.remove")}
              <span className="sr-only">: {title}</span>
            </Button>
          }
          title={t("images.removeDialog.title", { name: title })}
          description={t("images.removeDialog.description")}
          confirmLabel={t("images.remove")}
          isPending={remove.isPending}
          error={remove.error}
          onOpen={remove.reset}
          onConfirm={() => remove.mutate(undefined, { onSuccess: () => setRemoveOpen(false) })}
        />
      ) : null}
      <ImageCropSheet
        key={pickCount}
        src={src}
        title={title}
        aspect={aspect}
        round={round}
        onClose={() => setSrc(null)}
        onUpload={(image) => upload.mutateAsync(image)}
      />
    </div>
  );
}

/** A `<label>` styled as a button opens the file picker on Enter/Space like a real button. */
function clickOnEnter(event: KeyboardEvent<HTMLLabelElement>) {
  if (event.key === "Enter" || event.key === " ") {
    event.preventDefault();
    event.currentTarget.click();
  }
}
