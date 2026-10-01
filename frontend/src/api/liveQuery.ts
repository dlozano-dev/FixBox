import { ApiError } from "@/api/client";

/** How often shared data is polled so friends' changes show up (D-20, docs/frontend.md §3). */
export const LIVE_INTERVAL_MS = 15_000;

/**
 * Poll every 15 s while the tab is visible, and stop after a client error: a car or task a friend
 * deleted (or a car I was removed from) answers 404 forever. Focus/remount still retries it.
 */
export function liveRefetchInterval(query: { state: { error: unknown } }): number | false {
  const error = query.state.error;
  return error instanceof ApiError && error.status < 500 ? false : LIVE_INTERVAL_MS;
}

/** Spread into `useQuery` for the project detail, task list and task detail queries. */
export const liveQueryOptions = {
  refetchInterval: liveRefetchInterval,
  refetchIntervalInBackground: false,
  refetchOnWindowFocus: true,
} as const;
