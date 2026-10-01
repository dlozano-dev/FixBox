import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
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
