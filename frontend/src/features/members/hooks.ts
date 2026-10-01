import { useMutation, useQuery, useQueryClient, type QueryClient } from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";

type Schemas = components["schemas"];
export type ProjectMember = Schemas["ProjectMember"];
export type InvitationSummary = Schemas["InvitationSummary"];
export type CreatedInvitation = Schemas["CreatedInvitation"];
export type InvitationPreview = Schemas["InvitationPreview"];

/** Owner first, then by join date (D-49). */
export function useMembers(projectId: string) {
  return useQuery({
    queryKey: queryKeys.projectMembers(projectId),
    queryFn: () =>
      unwrap(api.GET("/api/v1/projects/{projectId}/members", { params: { path: { projectId } } })),
  });
}

/** Membership changes touch the car (member count), its tasks (participants) and calendars. */
function invalidateCarData(queryClient: QueryClient, projectId: string) {
  void queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
  void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
  void queryClient.invalidateQueries({ queryKey: queryKeys.tasks() });
  void queryClient.invalidateQueries({ queryKey: queryKeys.calendars() });
}

/** Owner removes a MEMBER; their task participations in the car go too. */
export function useRemoveMember(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (userId: string) =>
      unwrap(
        api.DELETE("/api/v1/projects/{projectId}/members/{userId}", {
          params: { path: { projectId, userId } },
        }),
      ),
    onSettled: () => invalidateCarData(queryClient, projectId),
  });
}

/** A MEMBER leaves the car. The car's cached data is only marked stale, not refetched (it would 404). */
export function useLeaveProject(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      unwrap(api.POST("/api/v1/projects/{projectId}/leave", { params: { path: { projectId } } })),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: queryKeys.project(projectId),
        refetchType: "none",
      });
      void queryClient.invalidateQueries({ queryKey: queryKeys.tasks(), refetchType: "none" });
      void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
      void queryClient.invalidateQueries({ queryKey: queryKeys.calendars() });
    },
  });
}

/** Active invitation links of a car (owner only), newest first. */
export function useInvitations(projectId: string) {
  return useQuery({
    queryKey: queryKeys.projectInvitations(projectId),
    queryFn: () =>
      unwrap(
        api.GET("/api/v1/projects/{projectId}/invitations", { params: { path: { projectId } } }),
      ),
  });
}

/** The response holds the link URL; it is never returned again. */
export function useCreateInvitation(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      unwrap(
        api.POST("/api/v1/projects/{projectId}/invitations", { params: { path: { projectId } } }),
      ),
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: queryKeys.projectInvitations(projectId) }),
  });
}

export function useRevokeInvitation(projectId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (invitationId: string) =>
      unwrap(
        api.DELETE("/api/v1/projects/{projectId}/invitations/{invitationId}", {
          params: { path: { projectId, invitationId } },
        }),
      ),
    onSettled: () =>
      queryClient.invalidateQueries({ queryKey: queryKeys.projectInvitations(projectId) }),
  });
}

/** Public preview; `alreadyMember` is null without a session. Errors are final, so no retries. */
export function useInvitationPreview(token: string) {
  return useQuery({
    queryKey: queryKeys.invitation(token),
    queryFn: () => unwrap(api.GET("/api/v1/invitations/{token}", { params: { path: { token } } })),
    retry: false,
  });
}

/** Idempotent: a member accepting again just gets the car id back. */
export function useAcceptInvitation(token: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      unwrap(api.POST("/api/v1/invitations/{token}/accept", { params: { path: { token } } })),
    onSuccess: ({ projectId }) => {
      void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
      void queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId) });
      void queryClient.invalidateQueries({ queryKey: queryKeys.calendars() });
    },
  });
}
