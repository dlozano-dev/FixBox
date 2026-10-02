import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useEffect } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, demoUser, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

// jsdom has no canvas, no WebP encoder and no storage server: fake the browser-only parts.
vi.mock("react-easy-crop", () => ({
  default: function FakeCropper({
    onCropComplete,
  }: {
    onCropComplete: (area: object, pixels: object) => void;
  }) {
    // Once, like a real crop settling; the callback is a new function on every render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => onCropComplete({}, { x: 0, y: 0, width: 400, height: 400 }), []);
    return <div data-testid="cropper" />;
  },
}));
vi.mock("./resize", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./resize")>()),
  cropToWebp: vi.fn(async () => ({
    full: new Blob(["full"], { type: "image/webp" }),
    thumb: new Blob(["th"], { type: "image/webp" }),
    width: 400,
    height: 400,
  })),
}));
const uploads = vi.hoisted(() => [] as string[]);
vi.mock("./upload", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./upload")>()),
  putFile: vi.fn(async (url: string, file: Blob, onProgress: (loaded: number) => void) => {
    uploads.push(url);
    onProgress(file.size);
  }),
}));

type ProjectDetail = components["schemas"]["ProjectDetail"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";
const urls = (name: string) => ({
  url: `http://storage.test/${name}.webp`,
  thumbUrl: `http://storage.test/${name}_thumb.webp`,
});

const car: ProjectDetail = {
  id: PROJECT_ID,
  brand: "Mercedes-Benz",
  model: "E280",
  version: null,
  year: 1998,
  fuelType: "PETROL",
  colorHex: null,
  initialCost: 0,
  myRole: "OWNER",
  owner: { id: demoUser.id, username: "demo", avatarThumbUrl: null },
  images: { MAIN: urls("main"), ENGINE: urls("engine") },
  memberCount: 1,
  taskCounts: { TODO: 0, READY: 0, SCHEDULED: 0, IN_PROGRESS: 0, COMPLETED: 0 },
  costSummary: { initialCost: 0, partsTotal: 0, expensesTotal: 0, totalInvested: 0 },
  createdAt: "2026-10-01T10:00:00Z",
  updatedAt: "2026-10-01T10:00:00Z",
};

const target = (prefix: string) => ({
  storageKey: `${prefix}/abc.webp`,
  uploadUrl: "http://storage.test/put-full",
  thumbStorageKey: `${prefix}/abc_thumb.webp`,
  thumbUploadUrl: "http://storage.test/put-thumb",
  expiresAt: "2026-10-01T10:10:00Z",
});

const photo = () => new File(["jpeg"], "car.jpg", { type: "image/jpeg" });
const imageWithSrc = (src: string) => document.querySelector(`img[src="${src}"]`);

beforeEach(async () => {
  localStorage.clear();
  uploads.length = 0;
  await changeLanguage("en");
  URL.createObjectURL = vi.fn(() => "blob:picked");
  URL.revokeObjectURL = vi.fn();
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Avatar on /me", () => {
  it("crops, previews and uploads a new avatar", async () => {
    const avatarTarget = target(`users/${demoUser.id}/avatar`);
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "POST /api/v1/users/me/avatar/upload-url": () => json(200, avatarTarget),
      "PUT /api/v1/users/me/avatar": () => json(200, { ...demoUser, avatar: urls("avatar") }),
    });
    const user = userEvent.setup();
    renderApp("/me");

    await user.upload(await screen.findByLabelText("Upload: Profile picture"), photo());
    expect(await screen.findByTestId("cropper")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Next" }));
    expect(await screen.findByAltText("Cropped image preview")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Upload" }));

    await waitFor(() => expect(api.calls("PUT /api/v1/users/me/avatar")).toHaveLength(1));
    expect(uploads.sort()).toEqual([
      "http://storage.test/put-full",
      "http://storage.test/put-thumb",
    ]);
    expect(api.calls("PUT /api/v1/users/me/avatar")[0]?.body).toEqual({
      storageKey: avatarTarget.storageKey,
      thumbStorageKey: avatarTarget.thumbStorageKey,
      width: 400,
      height: 400,
    });
    await waitFor(() => expect(screen.queryByTestId("cropper")).not.toBeInTheDocument());
    expect(imageWithSrc("http://storage.test/avatar_thumb.webp")).not.toBeNull();
    expect(screen.getByLabelText("Change: Profile picture")).toBeInTheDocument();
  });

  it("removes the avatar after confirming", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": () => json(200, { ...demoUser, avatar: urls("avatar") }),
      "DELETE /api/v1/users/me/avatar": noContent,
    });
    const user = userEvent.setup();
    renderApp("/me");

    await user.click(await screen.findByRole("button", { name: "Remove: Profile picture" }));
    await user.click(screen.getByRole("button", { name: "Remove" }));

    await waitFor(() => expect(api.calls("DELETE /api/v1/users/me/avatar")).toHaveLength(1));
    expect(await screen.findByText("de")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Remove: Profile picture" })).toBeNull();
  });
});

describe("Car images", () => {
  it("shows the main image on the overview and the category images on the tabs", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car),
      [`GET /api/v1/projects/${PROJECT_ID}/tasks`]: () =>
        json(200, { items: [], page: 0, size: 100, totalItems: 0, totalPages: 0 }),
    });
    renderApp(`/projects/${PROJECT_ID}`);

    await screen.findByRole("heading", { name: /Mercedes-Benz E280/ });
    expect(imageWithSrc("http://storage.test/main.webp")).not.toBeNull();
    const engineTab = screen.getByRole("tab", { name: "Engine" });
    expect(engineTab.querySelector("img")).toHaveAttribute(
      "src",
      "http://storage.test/engine_thumb.webp",
    );
    expect(screen.getByRole("tab", { name: "Interior" }).querySelector("img")).toBeNull();
  });

  it("uploads a slot image from the edit page", async () => {
    const slotTarget = target(`projects/${PROJECT_ID}/INTERIOR`);
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car),
      [`POST /api/v1/projects/${PROJECT_ID}/images/INTERIOR/upload-url`]: () =>
        json(200, slotTarget),
      [`PUT /api/v1/projects/${PROJECT_ID}/images/INTERIOR`]: () => json(200, urls("interior")),
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/edit`);

    await user.upload(await screen.findByLabelText("Upload: Interior"), photo());
    await user.click(await screen.findByRole("button", { name: "Next" }));
    await user.click(await screen.findByRole("button", { name: "Upload" }));

    await waitFor(() =>
      expect(api.calls(`PUT /api/v1/projects/${PROJECT_ID}/images/INTERIOR`)).toHaveLength(1),
    );
    expect(api.calls(`PUT /api/v1/projects/${PROJECT_ID}/images/INTERIOR`)[0]?.body).toMatchObject({
      storageKey: slotTarget.storageKey,
      thumbStorageKey: slotTarget.thumbStorageKey,
    });
    // The car is reloaded to show the new image.
    await waitFor(() =>
      expect(api.calls(`GET /api/v1/projects/${PROJECT_ID}`).length).toBeGreaterThan(1),
    );
  });

  it("shows the error when the upload is rejected and keeps the sheet open", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car),
      [`POST /api/v1/projects/${PROJECT_ID}/images/MAIN/upload-url`]: () =>
        json(200, target(`projects/${PROJECT_ID}/MAIN`)),
      [`PUT /api/v1/projects/${PROJECT_ID}/images/MAIN`]: () =>
        apiError(422, "IMAGE_UPLOAD_INVALID"),
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/edit`);

    await user.upload(await screen.findByLabelText("Change: Main image"), photo());
    await user.click(await screen.findByRole("button", { name: "Next" }));
    await user.click(await screen.findByRole("button", { name: "Upload" }));

    expect(
      await screen.findByText("The image upload could not be completed. Please try again."),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Upload" })).toBeEnabled();
  });
});
