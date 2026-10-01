import { useTranslation } from "react-i18next";
import { CarImage } from "@/components/CarImage";
import { cn } from "@/lib/utils";
import { type ImageSlot, useDeleteProjectImage, useUploadProjectImage } from "../hooks";
import { ImageUploadControls } from "./ImageUploadControls";

const SLOTS: ImageSlot[] = ["MAIN", "EXTERIOR", "INTERIOR", "ENGINE"];

/** Crop aspect per slot (docs/frontend.md §7). */
const SLOT_ASPECT: Record<ImageSlot, number> = {
  MAIN: 16 / 9,
  EXTERIOR: 4 / 3,
  INTERIOR: 4 / 3,
  ENGINE: 4 / 3,
};

/** The car's four image slots on the edit page (owner only). */
export function ProjectImagesSection({
  projectId,
  images,
}: {
  projectId: string;
  images: Partial<Record<ImageSlot, { thumbUrl: string }>>;
}) {
  const { t } = useTranslation();
  return (
    <section className="space-y-3 rounded-2xl border bg-surface p-4">
      <h2 className="font-medium">{t("images.carTitle")}</h2>
      <p className="text-sm text-text-secondary">{t("images.carDescription")}</p>
      <div className="grid gap-4 sm:grid-cols-2">
        {SLOTS.map((slot) => (
          <SlotField
            key={slot}
            projectId={projectId}
            slot={slot}
            thumbUrl={images[slot]?.thumbUrl ?? null}
          />
        ))}
      </div>
    </section>
  );
}

function SlotField({
  projectId,
  slot,
  thumbUrl,
}: {
  projectId: string;
  slot: ImageSlot;
  thumbUrl: string | null;
}) {
  const { t } = useTranslation();
  const upload = useUploadProjectImage(projectId, slot);
  const remove = useDeleteProjectImage(projectId, slot);
  const title = t(`images.slots.${slot}`);
  return (
    <div className={cn("space-y-2", slot === "MAIN" && "sm:col-span-2")}>
      <h3 className="text-sm font-medium text-text-secondary">{title}</h3>
      <CarImage
        src={thumbUrl}
        className={cn("rounded-xl border", slot !== "MAIN" && "aspect-4/3")}
      />
      <ImageUploadControls
        title={title}
        aspect={SLOT_ASPECT[slot]}
        hasImage={thumbUrl !== null}
        upload={upload}
        remove={remove}
      />
    </div>
  );
}
