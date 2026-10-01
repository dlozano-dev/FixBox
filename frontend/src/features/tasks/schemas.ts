import { z } from "zod";
import type { TaskCategory, TaskInput, TaskPriority } from "./hooks";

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
