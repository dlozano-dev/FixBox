import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";

type Schemas = components["schemas"];
export type Expense = Schemas["Expense"];
export type ExpenseInput = Schemas["ExpenseInput"];

/** Page size of the expenses list (the API default). */
export const EXPENSES_PAGE_SIZE = 20;

/** Expenses of a car, newest first, loaded page by page ("Load more"). */
export function useExpenses(projectId: string) {
  return useInfiniteQuery({
    queryKey: queryKeys.projectExpenses(projectId),
    initialPageParam: 0,
    queryFn: ({ pageParam }) =>
      unwrap(
        api.GET("/api/v1/projects/{projectId}/expenses", {
          params: { path: { projectId }, query: { page: pageParam, size: EXPENSES_PAGE_SIZE } },
        }),
      ),
    getNextPageParam: (last) => (last.page + 1 < last.totalPages ? last.page + 1 : undefined),
  });
}

/** Refreshes the car (cost summary) and, under its prefix, the expenses list. */
function invalidateCar(queryClient: QueryClient, projectId: string) {
  return queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
}

export function useCreateExpense(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: ExpenseInput) =>
      unwrap(
        api.POST("/api/v1/projects/{projectId}/expenses", {
          params: { path: { projectId } },
          body,
        }),
      ),
    onSuccess: () => invalidateCar(queryClient, projectId),
  });
}

export function useUpdateExpense(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ expenseId, body }: { expenseId: string; body: ExpenseInput }) =>
      unwrap(api.PUT("/api/v1/expenses/{expenseId}", { params: { path: { expenseId } }, body })),
    onSuccess: () => invalidateCar(queryClient, projectId),
  });
}

export function useDeleteExpense(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (expenseId: string) =>
      unwrap(api.DELETE("/api/v1/expenses/{expenseId}", { params: { path: { expenseId } } })),
    onSuccess: () => invalidateCar(queryClient, projectId),
  });
}

const ALL_STATUSES: Schemas["TaskSummary"]["status"][] = [
  "TODO",
  "READY",
  "SCHEDULED",
  "IN_PROGRESS",
  "COMPLETED",
];

/**
 * Every task of the car (completed too), for linking an expense. Ordered by category, then manual
 * order. Under the task lists prefix, so task changes refresh it.
 */
export function useExpenseTaskOptions(projectId: string, enabled: boolean) {
  return useQuery({
    queryKey: queryKeys.projectTasks(projectId, { status: ALL_STATUSES }),
    queryFn: () =>
      unwrap(
        api.GET("/api/v1/projects/{projectId}/tasks", {
          params: { path: { projectId }, query: { status: ALL_STATUSES, size: 100 } },
        }),
      ),
    enabled,
  });
}
