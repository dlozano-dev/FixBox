import { CarFront } from "lucide-react";
import { cn } from "@/lib/utils";

/** Shown until the car has a MAIN image (uploads arrive in FIX-060/061). */
export function CarImagePlaceholder({ className }: { className?: string }) {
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
