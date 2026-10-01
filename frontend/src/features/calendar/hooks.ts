import { useQuery } from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";

export type CalendarEvent = components["schemas"]["CalendarEvent"];

/** Scheduled tasks starting in `[from, to)`: of every car I'm in, or of one car with `projectId`. */
export function useCalendar(from: Date, to: Date, projectId?: string) {
  const query = { from: from.toISOString(), to: to.toISOString() };
  return useQuery({
    queryKey: projectId
      ? queryKeys.projectCalendar(projectId, query.from, query.to)
      : queryKeys.calendar(query.from, query.to),
    queryFn: () =>
      projectId
        ? unwrap(
            api.GET("/api/v1/projects/{projectId}/calendar", {
              params: { path: { projectId }, query },
            }),
          )
        : unwrap(api.GET("/api/v1/calendar", { params: { query } })),
    placeholderData: (previous) => previous,
  });
}
