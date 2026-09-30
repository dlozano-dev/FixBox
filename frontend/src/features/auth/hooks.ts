import { type QueryClient, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError, resetCsrfToken, unwrap } from "@/api/client";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";
import { changeLanguage, type Language } from "@/i18n";
import i18n from "@/i18n";

type Schemas = components["schemas"];
export type CurrentUser = Schemas["CurrentUser"];

/** The server-side language wins once logged in (docs/frontend.md §4). */
function applyUserLanguage(user: CurrentUser) {
  const language = user.language.toLowerCase() as Language;
  if (i18n.resolvedLanguage !== language) void changeLanguage(language);
}

/**
 * Switches the cached session: drops every other query (they belonged to the previous user) and
 * updates `me` in place, so mounted guards re-render and redirect.
 */
export function setSessionUser(queryClient: QueryClient, user: CurrentUser | null) {
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== queryKeys.me()[0] });
  queryClient.setQueryData(queryKeys.me(), user);
}

/** Current user, or `null` without a session. Every protected screen depends on it. */
export function useMe() {
  return useQuery({
    queryKey: queryKeys.me(),
    queryFn: async (): Promise<CurrentUser | null> => {
      try {
        const user = await unwrap(api.GET("/api/v1/auth/me"));
        applyUserLanguage(user);
        return user;
      } catch (error) {
        if (error instanceof ApiError && error.code === "AUTHENTICATION_REQUIRED") return null;
        throw error;
      }
    },
    staleTime: Infinity,
    retry: false,
  });
}

export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: Schemas["LoginRequest"]) => unwrap(api.POST("/api/v1/auth/login", { body })),
    onSuccess: (user) => {
      // The session id and CSRF token changed (docs/api.md §1).
      resetCsrfToken();
      applyUserLanguage(user);
      setSessionUser(queryClient, user);
    },
  });
}

export function useLogout() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => unwrap(api.POST("/api/v1/auth/logout")),
    onSettled: () => {
      resetCsrfToken();
      setSessionUser(queryClient, null);
      // A full load to plain /login (not /login?next=…) also drops any other in-memory state.
      window.location.assign("/login");
    },
  });
}

export function useRegister() {
  return useMutation({
    mutationFn: (body: Schemas["RegisterRequest"]) =>
      unwrap(api.POST("/api/v1/auth/register", { body })),
  });
}

export function useVerifyEmail() {
  return useMutation({
    mutationFn: (token: string) =>
      unwrap(api.POST("/api/v1/auth/verify-email", { body: { token } })),
  });
}

export function useResendVerification() {
  return useMutation({
    mutationFn: (email: string) =>
      unwrap(api.POST("/api/v1/auth/resend-verification", { body: { email } })),
  });
}

export function useForgotPassword() {
  return useMutation({
    mutationFn: (email: string) =>
      unwrap(api.POST("/api/v1/auth/forgot-password", { body: { email } })),
  });
}

export function useResetPassword() {
  return useMutation({
    mutationFn: (body: Schemas["ResetPasswordRequest"]) =>
      unwrap(api.POST("/api/v1/auth/reset-password", { body })),
  });
}

/** Keeps the current session; the backend ends every other session of the user. */
export function useChangePassword() {
  return useMutation({
    mutationFn: (body: Schemas["ChangePasswordRequest"]) =>
      unwrap(api.POST("/api/v1/auth/change-password", { body })),
  });
}

/** Saves the language on the server and updates the cached `me`. */
export function useUpdateSettings() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: Schemas["UpdateSettingsRequest"]) =>
      unwrap(api.PUT("/api/v1/users/me/settings", { body })),
    onSuccess: (user) => queryClient.setQueryData(queryKeys.me(), user),
  });
}
