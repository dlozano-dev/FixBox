import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
import { liveQueryOptions } from "@/api/liveQuery";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";

type Schemas = components["schemas"];
export type TaskInput = Schemas["TaskInput"];
export type TaskSummary = Schemas["TaskSummary"];
export type TaskDetail = Schemas["TaskDetail"];
export type TaskCategory = TaskSummary["category"];
export type TaskStatus = TaskSummary["status"];
export type TaskPriority = TaskSummary["priority"];

export const TASK_CATEGORIES: TaskCategory[] = ["EXTERIOR", "INTERIOR", "ENGINE"];
export const OPEN_STATUSES: TaskStatus[] = ["TODO", "READY", "SCHEDULED", "IN_PROGRESS"];

/** Max page size of the API; a category's list is loaded in one page. */
const LIST_SIZE = 100;

/**
 * Tasks of one category of a car. `status` empty = every open task in manual order (the API default);
 * COMPLETED comes back newest first.
 */
export function useProjectTasks(projectId: string, category: TaskCategory, status: TaskStatus[]) {
  return useQuery({
    queryKey: queryKeys.projectTasks(projectId, { category, status }),
    queryFn: () =>
      unwrap(
        api.GET("/api/v1/projects/{projectId}/tasks", {
          params: {
            path: { projectId },
            query: { category, status: status.length ? status : undefined, size: LIST_SIZE },
          },
        }),
      ),
    ...liveQueryOptions,
  });
}

export function useCreateTask(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: TaskInput) =>
      unwrap(
        api.POST("/api/v1/projects/{projectId}/tasks", { params: { path: { projectId } }, body }),
      ),
    onSuccess: (task) => {
      queryClient.setQueryData(queryKeys.task(task.id), task);
      // The car's detail (task counts) and every task list of the car.
      void queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
      void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
    },
  });
}

/** Sends the full ordered id list of the open tasks of a category. */
export function useReorderTasks(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: Schemas["ReorderTasksRequest"]) =>
      unwrap(
        api.PUT("/api/v1/projects/{projectId}/tasks/order", {
          params: { path: { projectId } },
          body,
        }),
      ),
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: queryKeys.projectTaskLists(projectId) }),
  });
}

export type TaskItem = Schemas["TaskItem"];
export type TaskItemInput = Schemas["TaskItemInput"];
export type TaskItemType = TaskItem["type"];
export type TaskAction = TaskDetail["allowedActions"][number];
type UserRef = Schemas["UserRef"];

export function useTask(taskId: string) {
  return useQuery({
    queryKey: queryKeys.task(taskId),
    queryFn: () => unwrap(api.GET("/api/v1/tasks/{taskId}", { params: { path: { taskId } } })),
    ...liveQueryOptions,
  });
}

/**
 * Every task/item mutation answers with the fresh `TaskDetail` (frontend.md §3): store it, then
 * refresh the car's detail (task counts), its task lists and the calendar (a schedule may have
 * changed, also through an item tick: SCHEDULED → TODO drops it).
 */
function useStoreTaskDetail() {
  const queryClient = useQueryClient();
  return (task: TaskDetail) => {
    queryClient.setQueryData(queryKeys.task(task.id), task);
    void queryClient.invalidateQueries({ queryKey: queryKeys.project(task.projectId) });
    void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
    void queryClient.invalidateQueries({ queryKey: queryKeys.calendars() });
  };
}

/** Saves the inline edits of a task (full `TaskInput`; changing category appends to the end). */
export function useUpdateTask(taskId: string) {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: (body: TaskInput) =>
      unwrap(api.PUT("/api/v1/tasks/{taskId}", { params: { path: { taskId } }, body })),
    onSuccess: store,
  });
}

export function useDeleteTask(taskId: string, projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      unwrap(api.DELETE("/api/v1/tasks/{taskId}", { params: { path: { taskId } } })),
    onSuccess: () => {
      queryClient.removeQueries({ queryKey: queryKeys.task(taskId) });
      void queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
      void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
      void queryClient.invalidateQueries({ queryKey: queryKeys.calendars() });
    },
  });
}

export function useAddTaskItem(taskId: string) {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: (body: TaskItemInput) =>
      unwrap(api.POST("/api/v1/tasks/{taskId}/items", { params: { path: { taskId } }, body })),
    onSuccess: store,
  });
}

export function useUpdateTaskItem() {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: ({ itemId, body }: { itemId: string; body: TaskItemInput }) =>
      unwrap(api.PUT("/api/v1/task-items/{itemId}", { params: { path: { itemId } }, body })),
    onSuccess: store,
  });
}

export function useDeleteTaskItem() {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: (itemId: string) =>
      unwrap(api.DELETE("/api/v1/task-items/{itemId}", { params: { path: { itemId } } })),
    onSuccess: store,
  });
}

/**
 * Optimistically patches the cached task, runs `mutationFn`, rolls back on error. While several of
 * these run at once only the last response is stored, so a fast second tick isn't undone by the
 * first answer.
 */
function useOptimisticTaskMutation<T>(
  taskId: string,
  kind: string,
  mutationFn: (variables: T) => Promise<TaskDetail>,
  patch: (task: TaskDetail, variables: T) => TaskDetail,
) {
  const queryClient = useQueryClient();
  const store = useStoreTaskDetail();
  const mutationKey = ["tasks", taskId, kind];
  const key = queryKeys.task(taskId);
  return useMutation({
    mutationKey,
    mutationFn,
    onMutate: async (variables: T) => {
      await queryClient.cancelQueries({ queryKey: key });
      const previous = queryClient.getQueryData<TaskDetail>(key);
      if (previous) queryClient.setQueryData(key, patch(previous, variables));
      return { previous };
    },
    onError: (_error, _variables, context) => {
      if (context?.previous) queryClient.setQueryData(key, context.previous);
    },
    onSuccess: (task) => {
      if (queryClient.isMutating({ mutationKey }) === 1) store(task);
    },
    onSettled: () => {
      if (queryClient.isMutating({ mutationKey }) === 1) {
        void queryClient.invalidateQueries({ queryKey: key });
      }
    },
  });
}

/** Ticks an item as available or not; the checkbox flips at once (frontend.md §3). */
export function useToggleTaskItem(taskId: string) {
  return useOptimisticTaskMutation(
    taskId,
    "toggle-item",
    ({ itemId, available }: { itemId: string; available: boolean }) =>
      unwrap(
        api.PUT("/api/v1/task-items/{itemId}/available", {
          params: { path: { itemId } },
          body: { available },
        }),
      ),
    // Only the checkbox and the counter; the status is the backend's to recalculate.
    (task, { itemId, available }) => {
      const items = task.items.map((item) => (item.id === itemId ? { ...item, available } : item));
      return {
        ...task,
        items,
        availableItemCount: items.filter((item) => item.available).length,
      };
    },
  );
}

/** Joins (`true`) or leaves (`false`) the task as `me`; the participant list changes at once. */
export function useSetParticipation(taskId: string, me: UserRef) {
  return useOptimisticTaskMutation(
    taskId,
    "participation",
    (join: boolean) => {
      const options = { params: { path: { taskId } } };
      return unwrap(
        join
          ? api.POST("/api/v1/tasks/{taskId}/participants/me", options)
          : api.DELETE("/api/v1/tasks/{taskId}/participants/me", options),
      );
    },
    (task, join) => ({
      ...task,
      participants: join
        ? [...task.participants.filter((user) => user.id !== me.id), me]
        : task.participants.filter((user) => user.id !== me.id),
      allowedActions: task.allowedActions.map((action) =>
        action === "JOIN" && join ? "LEAVE" : action === "LEAVE" && !join ? "JOIN" : action,
      ),
    }),
  );
}

// Workflow (domain.md §9, D-44). Not optimistic: the backend decides the new status.

export type ScheduleTaskRequest = Schemas["ScheduleTaskRequest"];
export type TaskTransition = "start" | "stop" | "complete";

/** Schedules a READY task or reschedules a SCHEDULED one. */
export function useScheduleTask(taskId: string) {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: (body: ScheduleTaskRequest) =>
      unwrap(api.POST("/api/v1/tasks/{taskId}/schedule", { params: { path: { taskId } }, body })),
    onSuccess: store,
  });
}

export function useUnscheduleTask(taskId: string) {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: () =>
      unwrap(api.DELETE("/api/v1/tasks/{taskId}/schedule", { params: { path: { taskId } } })),
    onSuccess: store,
  });
}

/** Start, stop or complete (participants only). */
export function useTaskTransition(taskId: string) {
  const store = useStoreTaskDetail();
  return useMutation({
    mutationFn: (transition: TaskTransition) => {
      const options = { params: { path: { taskId } } };
      return unwrap(
        transition === "start"
          ? api.POST("/api/v1/tasks/{taskId}/start", options)
          : transition === "stop"
            ? api.POST("/api/v1/tasks/{taskId}/stop", options)
            : api.POST("/api/v1/tasks/{taskId}/complete", options),
      );
    },
    onSuccess: store,
  });
}
