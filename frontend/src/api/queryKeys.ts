/** All TanStack Query keys (docs/frontend.md §3). Invalidate by prefix, e.g. `queryKeys.projects()`. */
export const queryKeys = {
  /** The logged-in user, or `null` when there is no session. */
  me: () => ["me"] as const,
  projects: () => ["projects"] as const,
  project: (projectId: string) => ["projects", projectId] as const,
  /** Prefix of every task list of a car. */
  projectTaskLists: (projectId: string) => ["projects", projectId, "tasks"] as const,
  projectTasks: (projectId: string, filters: object = {}) =>
    ["projects", projectId, "tasks", filters] as const,
  task: (taskId: string) => ["tasks", taskId] as const,
  /** Prefix of every calendar range. */
  calendars: () => ["calendar"] as const,
  calendar: (from: string, to: string) => ["calendar", from, to] as const,
  /** One car's calendar; under the same prefix so task mutations refresh it too. */
  projectCalendar: (projectId: string, from: string, to: string) =>
    ["calendar", from, to, projectId] as const,
};
