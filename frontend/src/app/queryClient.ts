import { MutationCache, QueryCache, QueryClient } from "@tanstack/react-query";
import { ApiError } from "@/api/client";
import { setSessionUser } from "@/features/auth/hooks";

/**
 * AUTHENTICATION_REQUIRED anywhere means the session is gone: drop the cached data and mark the user
 * as logged out, so ProtectedRoute sends them to `/login?next=<current path>` (docs/frontend.md §3).
 */
export function createQueryClient() {
  const onError = (error: unknown) => {
    if (error instanceof ApiError && error.code === "AUTHENTICATION_REQUIRED") {
      setSessionUser(queryClient, null);
    }
  };
  const queryClient = new QueryClient({
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
    defaultOptions: {
      queries: {
        staleTime: 10_000,
        // Client errors (401, 403, 404, 400) won't change on a retry.
        retry: (failureCount, error) =>
          failureCount < 1 && !(error instanceof ApiError && error.status < 500),
      },
    },
  });
  return queryClient;
}
