import { CarFront } from "lucide-react";
import { cn } from "@/lib/utils";

/**
 * A car image (16:9 by default), or the placeholder until one is uploaded (D-17). Lists pass the
 * thumb URL; only the car overview hero loads the full image (docs/frontend.md §6).
 */
export function CarImage({
  src,
  className,
  loading = "lazy",
}: {
  src?: string | null;
  className?: string;
  loading?: "lazy" | "eager";
}) {
  if (src) {
    return (
      <img
        src={src}
        alt=""
        loading={loading}
        className={cn("aspect-video w-full bg-primary/5 object-cover", className)}
      />
    );
  }
  return (
    <div
      className={cn(
        "flex aspect-video items-center justify-center bg-primary/5 text-primary/60",
        className,
      )}
      aria-hidden
    >
      <CarFront className="size-1/4 max-h-16 max-w-16" strokeWidth={1.5} />
    </div>
  );
}
