import { z } from "zod";
import {
  TASK_CATEGORIES,
  type TaskCategory,
  type TaskDetail,
  type TaskInput,
  type TaskItem,
  type TaskItemInput,
  type TaskItemType,
  type TaskPriority,
} from "./hooks";

// Mirrors the backend task rules (docs/api.md §8, D-39) for UX only. Messages are i18n keys.

export const TASK_PRIORITIES: TaskPriority[] = ["LOW", "MEDIUM", "HIGH"];
export const MAX_ESTIMATE_MINUTES = 10_080;

export const taskFormSchema = z.object({
  title: z.string().trim().min(1, "tasks.validation.required").max(200, "tasks.validation.tooLong"),
  priority: z.enum(TASK_PRIORITIES as [TaskPriority, ...TaskPriority[]]),
  description: z.string().trim().max(5000, "tasks.validation.tooLong"),
  estimatedDurationMinutes: z
    .string()
    .trim()
    .refine(
      (value) =>
        value === "" ||
        (/^\d+$/.test(value) && Number(value) >= 1 && Number(value) <= MAX_ESTIMATE_MINUTES),
      "tasks.validation.estimate",
    ),
});

export type TaskFormValues = z.input<typeof taskFormSchema>;

export const emptyTaskForm: TaskFormValues = {
  title: "",
  priority: "MEDIUM",
  description: "",
  estimatedDurationMinutes: "",
};

export function toTaskInput(values: TaskFormValues, category: TaskCategory): TaskInput {
  const estimate = values.estimatedDurationMinutes.trim();
  return {
    category,
    title: values.title.trim(),
    priority: values.priority,
    description: values.description.trim() || null,
    estimatedDurationMinutes: estimate === "" ? null : Number(estimate),
  };
}

/** Inline edit on the task page: the create form plus the category. */
export const taskEditSchema = taskFormSchema.extend({
  category: z.enum(TASK_CATEGORIES as [TaskCategory, ...TaskCategory[]]),
});

export type TaskEditValues = z.input<typeof taskEditSchema>;

export function toTaskEditForm(task: TaskDetail): TaskEditValues {
  return {
    title: task.title,
    priority: task.priority,
    category: task.category,
    description: task.description ?? "",
    estimatedDurationMinutes: task.estimatedDurationMinutes?.toString() ?? "",
  };
}

// Items (D-40). Decimals accept a comma, e.g. "12,50".
const decimal = /^\d{1,10}([.,]\d{1,2})?$/;
const toDecimal = (value: string) => Number(value.replace(",", "."));

export const itemFormSchema = z.object({
  type: z.enum(["PART", "TOOL"] as [TaskItemType, ...TaskItemType[]]),
  name: z.string().trim().min(1, "tasks.validation.required").max(200, "tasks.validation.tooLong"),
  quantity: z
    .string()
    .trim()
    .refine(
      (value) => value === "" || (decimal.test(value) && toDecimal(value) > 0),
      "tasks.validation.quantity",
    ),
  unitPrice: z
    .string()
    .trim()
    .refine((value) => value === "" || decimal.test(value), "tasks.validation.money"),
  url: z
    .string()
    .trim()
    .max(2048, "tasks.validation.tooLong")
    .refine((value) => value === "" || /^https?:\/\/\S+$/i.test(value), "tasks.validation.url"),
  notes: z.string().trim().max(5000, "tasks.validation.tooLong"),
  available: z.boolean(),
});

export type ItemFormValues = z.input<typeof itemFormSchema>;

export function emptyItemForm(type: TaskItemType): ItemFormValues {
  return { type, name: "", quantity: "1", unitPrice: "", url: "", notes: "", available: false };
}

export function toItemForm(item: TaskItem): ItemFormValues {
  return {
    type: item.type,
    name: item.name,
    quantity: item.quantity.toString(),
    unitPrice: item.unitPrice?.toString() ?? "",
    url: item.url ?? "",
    notes: item.notes ?? "",
    available: item.available,
  };
}

/** Full item object (PUT replaces every field; a missing `available` would mean false). */
export function toItemInput(values: ItemFormValues): TaskItemInput {
  const quantity = values.quantity.trim();
  const unitPrice = values.unitPrice.trim();
  return {
    type: values.type,
    name: values.name.trim(),
    quantity: quantity === "" ? null : toDecimal(quantity),
    unitPrice: unitPrice === "" ? null : toDecimal(unitPrice),
    url: values.url.trim() || null,
    notes: values.notes.trim() || null,
    available: values.available,
  };
}
