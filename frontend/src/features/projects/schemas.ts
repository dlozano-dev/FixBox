import { z } from "zod";
import type { FuelType, ProjectDetail, ProjectInput } from "./hooks";

// Mirrors the backend car rules (docs/domain.md §4, docs/api.md §6, D-38) for UX only.
// The form keeps every value as a string; `toProjectInput` converts it for the API.
// Messages are i18n keys.

export const FUEL_TYPES: FuelType[] = ["PETROL", "DIESEL", "HYBRID", "ELECTRIC", "LPG", "OTHER"];
export const MIN_YEAR = 1900;
export const NOTES_MAX_LENGTH = 5000;

const text = (max: number) => z.string().trim().max(max, "projects.validation.tooLong");
const required = (max: number) => text(max).min(1, "projects.validation.required");
const wholeNumber = z
  .string()
  .trim()
  .regex(/^\d*$/, "projects.validation.wholeNumber")
  .refine((value) => value === "" || Number(value) <= 2_147_483_647, "projects.validation.tooBig");

export function projectFormSchema(currentYear = new Date().getFullYear()) {
  return z.object({
    brand: required(60),
    model: required(60),
    version: text(60),
    year: z
      .string()
      .trim()
      .min(1, "projects.validation.required")
      .refine((value) => {
        const year = Number(value);
        return /^\d+$/.test(value) && year >= MIN_YEAR && year <= currentYear + 1;
      }, "projects.validation.year"),
    fuelType: z.enum(FUEL_TYPES as [FuelType, ...FuelType[]], "projects.validation.required"),
    powerHp: wholeNumber,
    displacementCc: wholeNumber,
    mileageKm: wholeNumber,
    chassis: text(60),
    bodyType: text(40),
    colorHex: z.string().regex(/^(#[0-9A-Fa-f]{6})?$/, "projects.validation.color"),
    initialCost: z
      .string()
      .trim()
      .regex(/^(\d{1,10}([.,]\d{1,2})?)?$/, "projects.validation.money"),
    notes: text(NOTES_MAX_LENGTH),
  });
}

export type ProjectFormValues = z.input<ReturnType<typeof projectFormSchema>>;

export const emptyProjectForm: ProjectFormValues = {
  brand: "",
  model: "",
  version: "",
  year: "",
  fuelType: "PETROL",
  powerHp: "",
  displacementCc: "",
  mileageKm: "",
  chassis: "",
  bodyType: "",
  colorHex: "",
  initialCost: "",
  notes: "",
};

const optionalText = (value: string) => value.trim() || null;
const optionalNumber = (value: string) => (value.trim() === "" ? null : Number(value.trim()));

/** Form values (already validated) → full `ProjectInput` body (PUT replaces every field). */
export function toProjectInput(values: ProjectFormValues): ProjectInput {
  return {
    brand: values.brand.trim(),
    model: values.model.trim(),
    version: optionalText(values.version),
    year: Number(values.year),
    fuelType: values.fuelType,
    powerHp: optionalNumber(values.powerHp),
    displacementCc: optionalNumber(values.displacementCc),
    mileageKm: optionalNumber(values.mileageKm),
    chassis: optionalText(values.chassis),
    bodyType: optionalText(values.bodyType),
    colorHex: values.colorHex || null,
    initialCost: optionalNumber(values.initialCost.replace(",", ".")),
    notes: optionalText(values.notes),
  };
}

const asText = (value: string | number | null | undefined) => (value == null ? "" : String(value));

export function toProjectForm(project: ProjectDetail): ProjectFormValues {
  return {
    brand: project.brand,
    model: project.model,
    version: asText(project.version),
    year: String(project.year),
    fuelType: project.fuelType,
    powerHp: asText(project.powerHp),
    displacementCc: asText(project.displacementCc),
    mileageKm: asText(project.mileageKm),
    chassis: asText(project.chassis),
    bodyType: asText(project.bodyType),
    colorHex: asText(project.colorHex),
    initialCost: project.initialCost == null ? "" : project.initialCost.toFixed(2),
    notes: asText(project.notes),
  };
}
