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
  type ScheduleTaskRequest,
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

// Scheduling (domain.md §10, D-44). Date and time are the browser's local time; the API gets a UTC
// instant.
export const MIN_SCHEDULE_MINUTES = 15;
export const MAX_SCHEDULE_MINUTES = 1440;
const DEFAULT_SCHEDULE_MINUTES = 60;

const toInstant = (date: string, time: string) => new Date(`${date}T${time}`);

export const scheduleFormSchema = z
  .object({
    date: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "tasks.validation.date"),
    time: z.string().regex(/^\d{2}:\d{2}$/, "tasks.validation.time"),
    durationMinutes: z
      .string()
      .trim()
      .refine(
        (value) =>
          /^\d+$/.test(value) &&
          Number(value) >= MIN_SCHEDULE_MINUTES &&
          Number(value) <= MAX_SCHEDULE_MINUTES,
        "tasks.validation.duration",
      ),
  })
  .refine((values) => !Number.isNaN(toInstant(values.date, values.time).getTime()), {
    path: ["time"],
    message: "tasks.validation.time",
  });

export type ScheduleFormValues = z.input<typeof scheduleFormSchema>;

const pad = (value: number) => value.toString().padStart(2, "0");

/**
 * The current schedule, or the next full hour from `now` with the task estimate (capped to the
 * schedule maximum) or 60 minutes.
 */
export function toScheduleForm(task: TaskDetail, now: Date = new Date()): ScheduleFormValues {
  let start: Date;
  if (task.scheduledStartAt) {
    start = new Date(task.scheduledStartAt);
  } else {
    start = new Date(now);
    start.setHours(start.getHours() + 1, 0, 0, 0);
  }
  const duration =
    task.scheduledDurationMinutes ??
    Math.max(
      MIN_SCHEDULE_MINUTES,
      Math.min(task.estimatedDurationMinutes ?? DEFAULT_SCHEDULE_MINUTES, MAX_SCHEDULE_MINUTES),
    );
  return {
    date: `${start.getFullYear()}-${pad(start.getMonth() + 1)}-${pad(start.getDate())}`,
    time: `${pad(start.getHours())}:${pad(start.getMinutes())}`,
    durationMinutes: duration.toString(),
  };
}

export function toScheduleRequest(values: ScheduleFormValues): ScheduleTaskRequest {
  return {
    startAt: toInstant(values.date, values.time).toISOString(),
    durationMinutes: Number(values.durationMinutes.trim()),
  };
}
