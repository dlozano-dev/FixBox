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
  /** Under the car's prefix, so invalidating the car refreshes them too. */
  projectMembers: (projectId: string) => ["projects", projectId, "members"] as const,
  projectInvitations: (projectId: string) => ["projects", projectId, "invitations"] as const,
  /** Under the car's prefix: expense changes invalidate the car (cost summary) and refresh these. */
  projectExpenses: (projectId: string) => ["projects", projectId, "expenses"] as const,
  /** Public preview of an invitation link. */
  invitation: (token: string) => ["invitations", token] as const,
  /** Prefix of every task detail. */
  tasks: () => ["tasks"] as const,
  task: (taskId: string) => ["tasks", taskId] as const,
  /** Prefix of every calendar range. */
  calendars: () => ["calendar"] as const,
  calendar: (from: string, to: string) => ["calendar", from, to] as const,
  /** One car's calendar; under the same prefix so task mutations refresh it too. */
  projectCalendar: (projectId: string, from: string, to: string) =>
    ["calendar", from, to, projectId] as const,
};
