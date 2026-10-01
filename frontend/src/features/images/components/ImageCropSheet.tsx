import { useEffect, useState } from "react";
import Cropper, { type Area, type Point } from "react-easy-crop";
import { useTranslation } from "react-i18next";
import { FormAlert } from "@/components/FormAlert";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from "@/components/ui/sheet";
import { errorMessageKey } from "@/lib/apiErrors";
import type { ImageUpload } from "../hooks";
import { cropToWebp, type CroppedImage, WebpUnsupportedError, zoomToFit } from "../resize";
import { StorageUploadError } from "../upload";

function imageErrorKey(error: unknown): string {
  if (error instanceof WebpUnsupportedError) return "images.errors.webpUnsupported";
  if (error instanceof StorageUploadError) return "images.errors.uploadFailed";
  return errorMessageKey(error);
}

/**
 * Crop → preview → upload with progress (docs/frontend.md §7). `src` is an object URL of the picked
 * file; the sheet is open while it is set. Give it a new `key` per picked file so it starts over.
 */
export function ImageCropSheet({
  src,
  title,
  aspect,
  round = false,
  onClose,
  onUpload,
}: {
  src: string | null;
  title: string;
  aspect: number;
  round?: boolean;
  onClose: () => void;
  onUpload: (upload: ImageUpload) => Promise<unknown>;
}) {
  const { t } = useTranslation();
  const [crop, setCrop] = useState<Point>({ x: 0, y: 0 });
  const [zoom, setZoom] = useState(1);
  // Below 1 the whole photo fits the frame (e.g. a portrait photo in 16:9); the rest is background.
  const [minZoom, setMinZoom] = useState(1);
  const [area, setArea] = useState<Area | null>(null);
  const [result, setResult] = useState<{ image: CroppedImage; previewUrl: string } | null>(null);
  const [progress, setProgress] = useState<number | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => (result ? () => URL.revokeObjectURL(result.previewUrl) : undefined), [result]);

  const next = async () => {
    if (!src || !area) return;
    setBusy(true);
    setError(null);
    try {
      const image = await cropToWebp(src, area);
      setResult({ image, previewUrl: URL.createObjectURL(image.thumb) });
    } catch (cropError) {
      setError(cropError);
    } finally {
      setBusy(false);
    }
  };

  const upload = async () => {
    if (!result) return;
    setBusy(true);
    setError(null);
    setProgress(0);
    try {
      await onUpload({ image: result.image, onProgress: setProgress });
      onClose();
    } catch (uploadError) {
      setError(uploadError);
      setProgress(null);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Sheet open={src !== null} onOpenChange={(open) => (!open && !busy ? onClose() : undefined)}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>{title}</SheetTitle>
          <SheetDescription>
            {t(result ? "images.crop.previewHint" : "images.crop.hint")}
          </SheetDescription>
        </SheetHeader>

        {result ? (
          <img
            src={result.previewUrl}
            alt={t("images.crop.previewAlt")}
            style={{ aspectRatio: aspect }}
            className={
              round
                ? "mx-auto w-48 rounded-full border object-cover"
                : "w-full rounded-xl border object-cover"
            }
          />
        ) : src ? (
          <>
            <div
              className="relative w-full overflow-hidden rounded-xl bg-black"
              style={{ aspectRatio: round ? 1 : aspect }}
            >
              <Cropper
                image={src}
                crop={crop}
                zoom={zoom}
                minZoom={minZoom}
                // Zoomed out, the photo is smaller than the frame and must be free to move inside it.
                restrictPosition={zoom >= 1}
                aspect={aspect}
                // The frame always fills the box (the box has the frame's shape); only the photo scales.
                objectFit="cover"
                cropShape={round ? "round" : "rect"}
                showGrid={!round}
                onCropChange={setCrop}
                onZoomChange={setZoom}
                onCropComplete={(_, pixels) => setArea(pixels)}
                onMediaLoaded={(media) =>
                  setMinZoom(
                    Math.min(1, zoomToFit(media.naturalWidth, media.naturalHeight, aspect)),
                  )
                }
              />
            </div>
            <label className="flex items-center gap-3 text-sm text-text-secondary">
              {t("images.crop.zoom")}
              <input
                type="range"
                min={minZoom}
                max={3}
                step={0.05}
                value={zoom}
                onChange={(event) => setZoom(Number(event.target.value))}
                className="h-11 flex-1 accent-primary"
              />
            </label>
          </>
        ) : null}

        {progress !== null ? (
          <div className="space-y-1">
            <div
              role="progressbar"
              aria-label={t("images.crop.uploading")}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-valuenow={Math.round(progress * 100)}
              className="h-2 overflow-hidden rounded-full bg-primary/10"
            >
              <div
                className="h-full bg-primary transition-[width]"
                style={{ width: `${Math.round(progress * 100)}%` }}
              />
            </div>
            <p className="text-sm text-text-secondary">
              {t("images.crop.progress", { percent: Math.round(progress * 100) })}
            </p>
          </div>
        ) : null}

        {error ? <FormAlert>{t(imageErrorKey(error))}</FormAlert> : null}

        <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
          {result ? (
            <>
              <Button variant="outline" disabled={busy} onClick={() => setResult(null)}>
                {t("images.crop.back")}
              </Button>
              <Button disabled={busy} onClick={() => void upload()}>
                {t("images.crop.upload")}
              </Button>
            </>
          ) : (
            <>
              <Button variant="outline" disabled={busy} onClick={onClose}>
                {t("common.cancel")}
              </Button>
              <Button disabled={busy || !area} onClick={() => void next()}>
                {t(busy ? "images.crop.preparing" : "images.crop.next")}
              </Button>
            </>
          )}
        </div>
      </SheetContent>
    </Sheet>
  );
}
