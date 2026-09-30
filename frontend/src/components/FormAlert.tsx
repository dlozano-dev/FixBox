import { AlertCircle, CheckCircle2 } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/** Form-level message above or below a form (server errors, confirmations). */
export function FormAlert({
  variant = "error",
  children,
}: {
  variant?: "error" | "success";
  children: ReactNode;
}) {
  const Icon = variant === "error" ? AlertCircle : CheckCircle2;
  return (
    <div
      role={variant === "error" ? "alert" : "status"}
      className={cn(
        "flex gap-2 rounded-xl border px-3 py-2.5 text-sm",
        variant === "error" ? "border-danger/40 bg-danger/10" : "border-success/40 bg-success/10",
      )}
    >
      <Icon
        className={cn(
          "mt-0.5 size-4 shrink-0",
          variant === "error" ? "text-danger" : "text-success",
        )}
        aria-hidden
      />
      <div className="space-y-2">{children}</div>
    </div>
  );
}
