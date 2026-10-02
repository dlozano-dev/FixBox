import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

type ProjectDetail = components["schemas"]["ProjectDetail"];
type TaskSummary = components["schemas"]["TaskSummary"];
type TaskDetail = components["schemas"]["TaskDetail"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";
const TASKS_ROUTE = `GET /api/v1/projects/${PROJECT_ID}/tasks`;
const demo = { id: "11111111-1111-1111-1111-111111111111", username: "demo", avatarThumbUrl: null };
const friend = {
  id: "44444444-4444-4444-4444-444444444444",
  username: "friend",
  avatarThumbUrl: null,
};

const e280: ProjectDetail = {
  id: PROJECT_ID,
  brand: "Mercedes-Benz",
  model: "E280",
  version: null,
  year: 1998,
  fuelType: "PETROL",
  colorHex: "#1E3A8A",
  myRole: "MEMBER",
  owner: demo,
  images: {},
  memberCount: 2,
  taskCounts: { TODO: 1, READY: 1, SCHEDULED: 0, IN_PROGRESS: 0, COMPLETED: 0 },
  costSummary: { initialCost: 0, partsTotal: 0, expensesTotal: 0, totalInvested: 0 },
  createdAt: "2026-10-01T10:00:00Z",
  updatedAt: "2026-10-01T10:00:00Z",
};

function task(id: string, title: string, overrides: Partial<TaskSummary> = {}): TaskSummary {
  return {
    id,
    projectId: PROJECT_ID,
    category: "EXTERIOR",
    title,
    priority: "MEDIUM",
    status: "READY",
    sortOrder: 0,
    itemCount: 0,
    availableItemCount: 0,
    participants: [demo],
    scheduledStartAt: null,
    scheduledDurationMinutes: null,
    ...overrides,
  };
}

const rust = task("a1", "Fix rust on rear arch", {
  status: "TODO",
  priority: "HIGH",
  itemCount: 4,
  availableItemCount: 3,
  participants: [demo, friend],
});
const wax = task("a2", "Wax the paint", {
  status: "SCHEDULED",
  scheduledStartAt: "2026-10-04T08:00:00Z",
  scheduledDurationMinutes: 120,
});
const polish = task("a3", "Polish headlights");

const page = (items: TaskSummary[]) =>
  json(200, { items, page: 0, size: 100, totalItems: items.length, totalPages: 1 });

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Task list", () => {
  it("shows the open tasks of the selected category as cards", async () => {
    const urls: URL[] = [];
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: (request) => {
        const url = new URL(request.url);
        urls.push(url);
        return page(url.searchParams.get("category") === "EXTERIOR" ? [rust, wax] : []);
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}`);

    const rustLink = await screen.findByRole("link", { name: /Fix rust on rear arch/ });
    expect(rustLink).toHaveAttribute("href", "/tasks/a1");
    expect(within(rustLink).getByText("To do")).toBeInTheDocument();
    expect(within(rustLink).getByText("High")).toBeInTheDocument();
    expect(within(rustLink).getByLabelText("3 of 4 items available")).toBeInTheDocument();
    expect(within(rustLink).getByText("Participants: demo, friend")).toBeInTheDocument();
    const waxLink = screen.getByRole("link", { name: /Wax the paint/ });
    expect(within(waxLink).getByText("Scheduled")).toBeInTheDocument();
    expect(within(waxLink).getByRole("time")).toHaveAttribute("datetime", "2026-10-04T08:00:00Z");
    expect(urls[0]?.searchParams.get("category")).toBe("EXTERIOR");
    expect(urls[0]?.searchParams.getAll("status")).toEqual([]);

    await user.click(screen.getByRole("tab", { name: "Engine" }));
    expect(
      await screen.findByText("No open tasks in Engine yet. Add the first one."),
    ).toBeVisible();
  });

  it("filters by status, incl. completed, and keeps the filter in the URL", async () => {
    const urls: URL[] = [];
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: (request) => {
        const url = new URL(request.url);
        urls.push(url);
        return url.searchParams.get("status") === "COMPLETED"
          ? page([task("c1", "Change wipers", { status: "COMPLETED" })])
          : page([rust, wax]);
      },
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/projects/${PROJECT_ID}`);

    await screen.findByRole("link", { name: /Fix rust/ });
    expect(screen.getAllByRole("button", { name: /^Move/ })).toHaveLength(4);
    await user.click(screen.getByRole("button", { name: "Completed" }));

    const completed = await screen.findByRole("link", { name: /Change wipers/ });
    expect(within(completed).getByText("Completed")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Completed" })).toHaveAttribute(
      "aria-pressed",
      "true",
    );
    expect(urls.at(-1)?.searchParams.getAll("status")).toEqual(["COMPLETED"]);
    expect(router.state.location.search).toBe("?status=COMPLETED");
    // Only the full open list can be reordered.
    expect(screen.queryByRole("button", { name: /^Move/ })).not.toBeInTheDocument();
  });

  it("moves a task down and sends the full order of the category", async () => {
    let order = [rust, wax, polish];
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: () => page(order),
      [`PUT /api/v1/projects/${PROJECT_ID}/tasks/order`]: () => {
        order = [wax, rust, polish];
        return noContent();
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}`);

    expect(
      await screen.findByRole("button", { name: "Move “Fix rust on rear arch” up" }),
    ).toBeDisabled();
    expect(screen.getByRole("button", { name: "Move “Polish headlights” down" })).toBeDisabled();
    await user.click(screen.getByRole("button", { name: "Move “Fix rust on rear arch” down" }));

    await waitFor(() => {
      const cards = screen
        .getAllByRole("link")
        .map((link) => link.getAttribute("href"))
        .filter((href) => href?.startsWith("/tasks/"));
      expect(cards).toEqual(["/tasks/a2", "/tasks/a1", "/tasks/a3"]);
    });
    expect(api.calls(`PUT /api/v1/projects/${PROJECT_ID}/tasks/order`)[0]?.body).toEqual({
      category: "EXTERIOR",
      taskIds: ["a2", "a1", "a3"],
    });
  });

  it("shows an error when the new order can't be saved", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: () => page([rust, wax]),
      [`PUT /api/v1/projects/${PROJECT_ID}/tasks/order`]: () =>
        apiError(400, "VALIDATION_ERROR", { taskIds: "must list every open task" }),
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}`);

    await user.click(
      await screen.findByRole("button", { name: "Move “Fix rust on rear arch” down" }),
    );
    expect(
      await screen.findByText("Couldn't save the new order. Please try again."),
    ).toBeInTheDocument();
  });

  it("creates a task in the selected category from the sheet", async () => {
    let tasks: TaskSummary[] = [];
    const created: TaskDetail = {
      ...task("n1", "Replace spark plugs", { category: "ENGINE", priority: "HIGH" }),
      description: null,
      estimatedDurationMinutes: 90,
      items: [],
      estimatedPartsCost: 0,
      project: { id: PROJECT_ID, brand: "Mercedes-Benz", model: "E280", myRole: "MEMBER" },
      allowedActions: ["EDIT", "SCHEDULE", "LEAVE"],
      createdBy: demo,
      createdAt: "2026-10-01T10:00:00Z",
      updatedAt: "2026-10-01T10:00:00Z",
    };
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: () => page(tasks),
      [`POST /api/v1/projects/${PROJECT_ID}/tasks`]: () => {
        tasks = [created];
        return json(201, created);
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}?category=ENGINE`);

    await user.click(await screen.findByRole("button", { name: "Add task" }));
    const sheet = await screen.findByRole("dialog", { name: "New task" });
    await user.type(within(sheet).getByLabelText("Estimate (min)"), "0");
    await user.click(within(sheet).getByRole("button", { name: "Add task" }));
    expect(await within(sheet).findByText("This field is required.")).toBeInTheDocument();
    expect(
      within(sheet).getByText("Enter whole minutes, from 1 to 10080 (one week)."),
    ).toBeInTheDocument();
    expect(api.calls(`POST /api/v1/projects/${PROJECT_ID}/tasks`)).toEqual([]);

    await user.type(within(sheet).getByLabelText("Title"), "  Replace spark plugs ");
    await user.selectOptions(within(sheet).getByLabelText("Priority"), "HIGH");
    await user.clear(within(sheet).getByLabelText("Estimate (min)"));
    await user.type(within(sheet).getByLabelText("Estimate (min)"), "90");
    await user.click(within(sheet).getByRole("button", { name: "Add task" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(await screen.findByRole("link", { name: /Replace spark plugs/ })).toBeInTheDocument();
    expect(api.calls(`POST /api/v1/projects/${PROJECT_ID}/tasks`)[0]?.body).toEqual({
      category: "ENGINE",
      title: "Replace spark plugs",
      priority: "HIGH",
      description: null,
      estimatedDurationMinutes: 90,
    });
  });

  it("shows an error state with retry when the list fails", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [TASKS_ROUTE]: () => apiError(500, "INTERNAL_ERROR"),
    });
    renderApp(`/projects/${PROJECT_ID}`);
    expect(
      await screen.findByRole("button", { name: "Try again" }, { timeout: 3000 }),
    ).toBeInTheDocument();
  });
});
