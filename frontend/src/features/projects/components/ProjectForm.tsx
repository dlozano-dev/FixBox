import { zodResolver } from "@hookform/resolvers/zod";
import { X } from "lucide-react";
import { useMemo, type ReactNode } from "react";
import { useForm, useWatch, type Path } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { ApiError } from "@/api/client";
import { FormAlert } from "@/components/FormAlert";
import { FieldShell, FormField, nativeSelectClass } from "@/components/FormField";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { applyValidationErrors, errorMessageKey } from "@/lib/apiErrors";
import { cn } from "@/lib/utils";
import type { ProjectInput } from "../hooks";
import { FUEL_TYPES, projectFormSchema, toProjectInput, type ProjectFormValues } from "../schemas";

/** i18n key shown on a field when the backend rejects it (VALIDATION_ERROR details). */
const SERVER_FIELD_MESSAGES: Partial<Record<Path<ProjectFormValues>, string>> = {
  brand: "projects.validation.invalid",
  model: "projects.validation.invalid",
  version: "projects.validation.invalid",
  year: "projects.validation.year",
  fuelType: "projects.validation.invalid",
  powerHp: "projects.validation.wholeNumber",
  displacementCc: "projects.validation.wholeNumber",
  mileageKm: "projects.validation.wholeNumber",
  chassis: "projects.validation.invalid",
  bodyType: "projects.validation.invalid",
  colorHex: "projects.validation.color",
  initialCost: "projects.validation.money",
  notes: "projects.validation.tooLong",
};

/** Create and edit form for a car (all fields of `ProjectInput`). */
export function ProjectForm({
  defaultValues,
  submitLabel,
  isPending,
  error,
  onSubmit,
}: {
  defaultValues: ProjectFormValues;
  submitLabel: string;
  isPending: boolean;
  error: unknown;
  onSubmit: (input: ProjectInput, callbacks: { onError: (error: unknown) => void }) => void;
}) {
  const { t } = useTranslation();
  const schema = useMemo(() => projectFormSchema(), []);
  const form = useForm<ProjectFormValues>({ resolver: zodResolver(schema), defaultValues });
  const { errors } = form.formState;
  const colorHex = useWatch({ control: form.control, name: "colorHex" });

  const submit = form.handleSubmit((values) =>
    onSubmit(toProjectInput(values), {
      onError: (failure) => applyValidationErrors(failure, form.setError, SERVER_FIELD_MESSAGES),
    }),
  );
  const showFormError =
    error != null && !(error instanceof ApiError && error.code === "VALIDATION_ERROR");

  return (
    <form onSubmit={submit} noValidate className="space-y-6">
      {showFormError ? <FormAlert>{t(errorMessageKey(error))}</FormAlert> : null}

      <Section title={t("projects.form.vehicle")}>
        <FormField
          label={t("projects.fields.brand")}
          placeholder={t("projects.placeholders.brand")}
          autoComplete="off"
          error={errors.brand}
          {...form.register("brand")}
        />
        <FormField
          label={t("projects.fields.model")}
          placeholder={t("projects.placeholders.model")}
          autoComplete="off"
          error={errors.model}
          {...form.register("model")}
        />
        <FormField
          label={t("projects.fields.version")}
          hint={t("common.optional")}
          autoComplete="off"
          error={errors.version}
          {...form.register("version")}
        />
        <div className="grid grid-cols-2 gap-4">
          <FormField
            label={t("projects.fields.year")}
            inputMode="numeric"
            error={errors.year}
            {...form.register("year")}
          />
          <FieldShell label={t("projects.fields.fuelType")} error={errors.fuelType}>
            {(fieldProps) => (
              <select {...fieldProps} {...form.register("fuelType")} className={nativeSelectClass}>
                {FUEL_TYPES.map((fuel) => (
                  <option key={fuel} value={fuel}>
                    {t(`projects.fuelType.${fuel}`)}
                  </option>
                ))}
              </select>
            )}
          </FieldShell>
        </div>
        <div className="grid grid-cols-2 gap-4">
          <FormField
            label={t("projects.fields.chassis")}
            hint={t("common.optional")}
            autoComplete="off"
            error={errors.chassis}
            {...form.register("chassis")}
          />
          <FormField
            label={t("projects.fields.bodyType")}
            hint={t("common.optional")}
            autoComplete="off"
            error={errors.bodyType}
            {...form.register("bodyType")}
          />
        </div>
        <div className="grid grid-cols-2 gap-4">
          <FormField
            label={t("projects.fields.powerHp")}
            hint={t("common.optional")}
            inputMode="numeric"
            error={errors.powerHp}
            {...form.register("powerHp")}
          />
          <FormField
            label={t("projects.fields.displacementCc")}
            hint={t("common.optional")}
            inputMode="numeric"
            error={errors.displacementCc}
            {...form.register("displacementCc")}
          />
        </div>
        <FormField
          label={t("projects.fields.mileageKm")}
          hint={t("common.optional")}
          inputMode="numeric"
          error={errors.mileageKm}
          {...form.register("mileageKm")}
        />
      </Section>

      <Section title={t("projects.form.more")}>
        <FieldShell label={t("projects.fields.colorHex")} error={errors.colorHex}>
          {(fieldProps) => (
            <div className="flex items-center gap-3">
              <input
                {...fieldProps}
                type="color"
                value={colorHex || "#000000"}
                onChange={(event) =>
                  form.setValue("colorHex", event.target.value.toUpperCase(), {
                    shouldDirty: true,
                    shouldValidate: true,
                  })
                }
                className="h-11 w-16 shrink-0 cursor-pointer rounded-xl border bg-surface p-1"
              />
              <span className={cn("text-sm", colorHex ? "font-mono" : "text-text-secondary")}>
                {colorHex || t("projects.form.noColor")}
              </span>
              {colorHex ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={() => form.setValue("colorHex", "", { shouldDirty: true })}
                >
                  <X aria-hidden />
                  {t("projects.form.clearColor")}
                </Button>
              ) : null}
            </div>
          )}
        </FieldShell>
        <FormField
          label={t("projects.fields.initialCost")}
          hint={t("projects.hints.initialCost")}
          inputMode="decimal"
          error={errors.initialCost}
          {...form.register("initialCost")}
        />
        <FieldShell
          label={t("projects.fields.notes")}
          hint={t("common.optional")}
          error={errors.notes}
        >
          {(fieldProps) => <Textarea {...fieldProps} rows={4} {...form.register("notes")} />}
        </FieldShell>
      </Section>

      <Button type="submit" className="w-full" disabled={isPending}>
        {submitLabel}
      </Button>
    </form>
  );
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <fieldset className="space-y-4 rounded-2xl border bg-surface p-4">
      <legend className="px-1 text-sm font-medium text-text-secondary">{title}</legend>
      {children}
    </fieldset>
  );
}
