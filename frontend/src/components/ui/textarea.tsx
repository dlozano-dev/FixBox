import * as React from "react";
import { cn } from "@/lib/utils";

// shadcn Textarea adapted to FixBox tokens; same look as Input.
function Textarea({ className, ...props }: React.ComponentProps<"textarea">) {
  return (
    <textarea
      data-slot="textarea"
      className={cn(
        "min-h-24 w-full min-w-0 rounded-xl border bg-surface px-3 py-2.5 text-base text-text transition-[color,box-shadow] outline-none placeholder:text-text-secondary disabled:cursor-not-allowed disabled:opacity-50",
        "focus-visible:border-primary focus-visible:ring-[3px] focus-visible:ring-primary/30",
        "aria-invalid:border-danger aria-invalid:ring-danger/20",
        className,
      )}
      {...props}
    />
  );
}

export { Textarea };
