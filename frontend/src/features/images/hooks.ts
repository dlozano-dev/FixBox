import { type QueryClient, useMutation, useQueryClient } from "@tanstack/react-query";
import { api, unwrap } from "@/api/client";
import { queryKeys } from "@/api/queryKeys";
import type { components } from "@/api/schema";
import type { CurrentUser } from "@/features/auth/hooks";
import type { CroppedImage } from "./resize";
import { putFile } from "./upload";

type Schemas = components["schemas"];
export type ImageSlot = keyof Schemas["ProjectImages"];
export type ImageUrls = Schemas["ImageUrls"];

export interface ImageUpload {
  image: CroppedImage;
  /** Fraction 0..1 of both files' bytes sent so far. */
  onProgress?: (fraction: number) => void;
}

/** PUTs both files to the presigned URLs and returns the body for the confirm call (docs/api.md §6). */
async function uploadFiles(
  target: Schemas["UploadTarget"],
  { image, onProgress }: ImageUpload,
): Promise<Schemas["ImageConfirm"]> {
  const total = image.full.size + image.thumb.size;
  const loaded = { full: 0, thumb: 0 };
  const report = () => onProgress?.(total ? (loaded.full + loaded.thumb) / total : 1);
  await Promise.all([
    putFile(target.uploadUrl, image.full, (bytes) => {
      loaded.full = bytes;
      report();
    }),
    putFile(target.thumbUploadUrl, image.thumb, (bytes) => {
      loaded.thumb = bytes;
      report();
    }),
  ]);
  return {
    storageKey: target.storageKey,
    thumbStorageKey: target.thumbStorageKey,
    width: image.width,
    height: image.height,
  };
}

function refreshCar(queryClient: QueryClient, projectId: string) {
  void queryClient.invalidateQueries({ queryKey: queryKeys.project(projectId), exact: true });
  void queryClient.invalidateQueries({ queryKey: queryKeys.projects(), exact: true });
}

/** Avatars appear in every `UserRef`: members, participants, task cards. */
function refreshAvatar(queryClient: QueryClient, user: CurrentUser) {
  queryClient.setQueryData(queryKeys.me(), user);
  void queryClient.invalidateQueries({ queryKey: queryKeys.projects() });
  void queryClient.invalidateQueries({ queryKey: queryKeys.tasks() });
}

export function useUploadProjectImage(projectId: string, slot: ImageSlot) {
  const queryClient = useQueryClient();
  const path = { projectId, slot };
  return useMutation({
    mutationFn: async (upload: ImageUpload) => {
      const target = await unwrap(
        api.POST("/api/v1/projects/{projectId}/images/{slot}/upload-url", { params: { path } }),
      );
      const body = await uploadFiles(target, upload);
      return unwrap(
        api.PUT("/api/v1/projects/{projectId}/images/{slot}", { params: { path }, body }),
      );
    },
    onSuccess: () => refreshCar(queryClient, projectId),
  });
}

export function useDeleteProjectImage(projectId: string, slot: ImageSlot) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () =>
      unwrap(
        api.DELETE("/api/v1/projects/{projectId}/images/{slot}", {
          params: { path: { projectId, slot } },
        }),
      ),
    onSuccess: () => refreshCar(queryClient, projectId),
  });
}

export function useUploadAvatar() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async (upload: ImageUpload) => {
      const target = await unwrap(api.POST("/api/v1/users/me/avatar/upload-url"));
      const body = await uploadFiles(target, upload);
      return unwrap(api.PUT("/api/v1/users/me/avatar", { body }));
    },
    onSuccess: (user) => refreshAvatar(queryClient, user),
  });
}

export function useDeleteAvatar() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => unwrap(api.DELETE("/api/v1/users/me/avatar")),
    onSuccess: () => {
      const user = queryClient.getQueryData<CurrentUser | null>(queryKeys.me());
      if (user) refreshAvatar(queryClient, { ...user, avatar: null });
    },
  });
}
