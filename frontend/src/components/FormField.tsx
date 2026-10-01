import { useId, type ComponentProps, type ReactNode } from "react";
import type { FieldError } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";

type FormFieldProps = ComponentProps<typeof Input> & {
  label: string;
  hint?: string;
  /** Its `message` is an i18n key. */
  error?: FieldError;
};

/** Label + input + hint/error, wired for screen readers. Spread `register("field")` into it. */
export function FormField({ label, hint, error, ...inputProps }: FormFieldProps) {
  const { t } = useTranslation();
  const id = useId();
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined;
  return (
    <div className="space-y-2">
      <Label htmlFor={id}>{label}</Label>
      <Input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        {...inputProps}
      />
      {error?.message ? (
        <p id={`${id}-error`} className="text-sm text-danger">
          {t(error.message)}
        </p>
      ) : hint ? (
        <p id={`${id}-hint`} className="text-sm text-text-secondary">
          {hint}
        </p>
      ) : null}
    </div>
  );
}

/** Styles a native `<select>` like `Input` (use inside `FieldShell`). */
export const nativeSelectClass =
  "h-11 w-full rounded-xl border bg-surface px-3 text-base text-text outline-none focus-visible:border-primary focus-visible:ring-[3px] focus-visible:ring-primary/30";

interface FieldProps {
  id: string;
  "aria-invalid"?: boolean;
  "aria-describedby"?: string;
}

/** Same label/hint/error layout as `FormField`, for controls that are not an `Input`. */
export function FieldShell({
  label,
  hint,
  error,
  children,
}: {
  label: string;
  hint?: string;
  error?: FieldError;
  children: (props: FieldProps) => ReactNode;
}) {
  const { t } = useTranslation();
  const id = useId();
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined;
  return (
    <div className="space-y-2">
      <Label htmlFor={id}>{label}</Label>
      {children({
        id,
        "aria-invalid": error ? true : undefined,
        "aria-describedby": describedBy,
      })}
      {error?.message ? (
        <p id={`${id}-error`} className="text-sm text-danger">
          {t(error.message)}
        </p>
      ) : hint ? (
        <p id={`${id}-hint`} className="text-sm text-text-secondary">
          {hint}
        </p>
      ) : null}
    </div>
  );
}
