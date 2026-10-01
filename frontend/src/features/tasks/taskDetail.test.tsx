import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

type TaskDetail = components["schemas"]["TaskDetail"];
type TaskItem = components["schemas"]["TaskItem"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";
const TASK_ID = "33333333-3333-3333-3333-333333333333";
const TASK_ROUTE = `/api/v1/tasks/${TASK_ID}`;
const demo = { id: "11111111-1111-1111-1111-111111111111", username: "demo", avatarThumbUrl: null };
const friend = {
  id: "44444444-4444-4444-4444-444444444444",
  username: "friend",
  avatarThumbUrl: null,
};

function item(id: string, name: string, overrides: Partial<TaskItem> = {}): TaskItem {
  return {
    id,
    type: "PART",
    name,
    quantity: 1,
    unitPrice: null,
    url: null,
    notes: null,
    available: false,
    sortOrder: 0,
    ...overrides,
  };
}

const pads = item("i1", "Brake pads", { quantity: 2, unitPrice: 24.5, available: true });
const discs = item("i2", "Brake discs", {
  unitPrice: 60,
  url: "https://parts.example.com/discs",
  notes: "Front axle",
});
const wrench = item("i3", "Torque wrench", { type: "TOOL" });

function detail(overrides: Partial<TaskDetail> = {}): TaskDetail {
  return {
    id: TASK_ID,
    projectId: PROJECT_ID,
    category: "ENGINE",
    title: "Replace brakes",
    priority: "HIGH",
    status: "TODO",
    sortOrder: 0,
    itemCount: 3,
    availableItemCount: 1,
    participants: [friend],
    scheduledStartAt: null,
    scheduledDurationMinutes: null,
    description: "Front first",
    estimatedDurationMinutes: 120,
    items: [pads, discs, wrench],
    estimatedPartsCost: 109,
    project: {
      id: PROJECT_ID,
      brand: "Mercedes-Benz",
      model: "E280",
      colorHex: "#1E3A8A",
      myRole: "MEMBER",
    },
    allowedActions: ["EDIT", "JOIN"],
    createdBy: friend,
    createdAt: "2026-10-01T10:00:00Z",
    updatedAt: "2026-10-01T10:00:00Z",
    ...overrides,
  };
}

/** A response the test releases by hand, to look at the optimistic state in between. */
function deferred() {
  let release: (response: Response) => void = () => undefined;
  const promise = new Promise<Response>((resolve) => (release = resolve));
  return { promise, release };
}

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Task detail", () => {
  it("shows the task, the missing items, both checklists, the parts cost and participants", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
    });
    renderApp(`/tasks/${TASK_ID}`);

    expect(await screen.findByLabelText("Title")).toHaveValue("Replace brakes");
    expect(screen.getByLabelText("Category")).toHaveValue("ENGINE");
    expect(screen.getByLabelText("Priority")).toHaveValue("HIGH");
    expect(screen.getByLabelText("Estimate (min)")).toHaveValue("120");
    expect(screen.getByLabelText("Description")).toHaveValue("Front first");
    expect(screen.getByRole("link", { name: /Mercedes-Benz E280/ })).toHaveAttribute(
      "href",
      `/projects/${PROJECT_ID}?category=ENGINE`,
    );
    expect(screen.getByText("Missing: Brake discs, Torque wrench")).toBeInTheDocument();

    const parts = screen.getByRole("region", { name: /Parts/ });
    expect(within(parts).getByRole("checkbox", { name: "Brake pads available" })).toBeChecked();
    expect(within(parts).getByText(/× 2 · €24.50 each/)).toBeInTheDocument();
    expect(within(parts).getByRole("link", { name: "parts.example.com" })).toHaveAttribute(
      "href",
      "https://parts.example.com/discs",
    );
    expect(within(parts).getByText("Front axle")).toBeInTheDocument();
    expect(within(parts).getByText("€109.00")).toBeInTheDocument();
    const tools = screen.getByRole("region", { name: /Tools/ });
    expect(
      within(tools).getByRole("checkbox", { name: "Torque wrench available" }),
    ).not.toBeChecked();

    const people = screen.getByRole("region", { name: "Participants" });
    expect(within(people).getByText("friend")).toBeInTheDocument();
    expect(within(people).getByRole("button", { name: "Join" })).toBeInTheDocument();
    // Members can't delete (no DELETE in allowedActions).
    expect(screen.queryByRole("button", { name: "Delete task" })).not.toBeInTheDocument();
  });

  it("autosaves inline edits after a pause and shows Saved", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`PUT ${TASK_ROUTE}`]: () => json(200, detail({ title: "Replace all brakes" })),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const title = await screen.findByLabelText("Title");
    await user.clear(title);
    await user.type(title, "Replace all brakes");
    await user.selectOptions(screen.getByLabelText("Category"), "EXTERIOR");

    expect(await screen.findByText("Saved", {}, { timeout: 3000 })).toBeInTheDocument();
    // One save for the whole burst of changes.
    expect(api.calls(`PUT ${TASK_ROUTE}`)).toEqual([
      {
        route: `PUT ${TASK_ROUTE}`,
        body: {
          category: "EXTERIOR",
          title: "Replace all brakes",
          priority: "HIGH",
          description: "Front first",
          estimatedDurationMinutes: 120,
        },
      },
    ]);
  });

  it("keeps the input and shows an error when a save fails; doesn't save invalid values", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`PUT ${TASK_ROUTE}`]: () => apiError(500, "INTERNAL_ERROR"),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const estimate = await screen.findByLabelText("Estimate (min)");
    await user.clear(estimate);
    await user.type(estimate, "0");
    expect(
      await screen.findByText("Enter whole minutes, from 1 to 10080 (one week)."),
    ).toBeInTheDocument();
    await new Promise((resolve) => setTimeout(resolve, 800));
    expect(api.calls(`PUT ${TASK_ROUTE}`)).toEqual([]);

    await user.type(estimate, "5");
    expect(
      await screen.findByText(/Couldn't save your changes/, {}, { timeout: 3000 }),
    ).toBeInTheDocument();
    expect(estimate).toHaveValue("05");
    expect(api.calls(`PUT ${TASK_ROUTE}`)[0]?.body).toMatchObject({ estimatedDurationMinutes: 5 });
  });

  it("ticks an item at once and stores the recalculated task", async () => {
    const response = deferred();
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`PUT /api/v1/task-items/i3/available`]: () => response.promise,
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const checkbox = await screen.findByRole("checkbox", { name: "Torque wrench available" });
    await user.click(checkbox);
    expect(checkbox).toBeChecked();
    expect(api.calls(`PUT /api/v1/task-items/i3/available`)[0]?.body).toEqual({ available: true });

    response.release(
      json(
        200,
        detail({ items: [pads, discs, { ...wrench, available: true }], availableItemCount: 2 }),
      ),
    );
    expect(await screen.findByText("Missing: Brake discs")).toBeInTheDocument();
    expect(checkbox).toBeChecked();
  });

  it("rolls the tick back with a toast when it fails", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`PUT /api/v1/task-items/i1/available`]: () => apiError(422, "TASK_COMPLETED"),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const checkbox = await screen.findByRole("checkbox", { name: "Brake pads available" });
    await user.click(checkbox);
    expect(
      await screen.findByText(
        "Couldn't update the item. This task is completed and can't be changed.",
      ),
    ).toBeInTheDocument();
    expect(checkbox).toBeChecked();
  });

  it("adds a part from the sheet with validation", async () => {
    const added = item("i4", "Brake fluid", { quantity: 1.5, unitPrice: 12.5 });
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`POST ${TASK_ROUTE}/items`]: () =>
        json(201, detail({ items: [pads, discs, added, wrench] })),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    await user.click(await screen.findByRole("button", { name: "Add part" }));
    const sheet = await screen.findByRole("dialog", { name: "New part" });
    await user.clear(within(sheet).getByLabelText("Quantity"));
    await user.type(within(sheet).getByLabelText("Quantity"), "0");
    await user.type(within(sheet).getByLabelText("Link"), "ftp://x");
    await user.click(within(sheet).getByRole("button", { name: "Add" }));
    expect(await within(sheet).findByText("This field is required.")).toBeInTheDocument();
    expect(
      within(sheet).getByText("Enter a number above 0, with up to 2 decimals."),
    ).toBeInTheDocument();
    expect(
      within(sheet).getByText("Enter a link starting with http:// or https://."),
    ).toBeInTheDocument();

    await user.type(within(sheet).getByLabelText("Name"), " Brake fluid ");
    await user.clear(within(sheet).getByLabelText("Quantity"));
    await user.type(within(sheet).getByLabelText("Quantity"), "1,5");
    await user.type(within(sheet).getByLabelText("Unit price (€)"), "12,50");
    await user.clear(within(sheet).getByLabelText("Link"));
    await user.click(within(sheet).getByRole("button", { name: "Add" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(screen.getByRole("checkbox", { name: "Brake fluid available" })).toBeInTheDocument();
    expect(api.calls(`POST ${TASK_ROUTE}/items`)[0]?.body).toEqual({
      type: "PART",
      name: "Brake fluid",
      quantity: 1.5,
      unitPrice: 12.5,
      url: null,
      notes: null,
      available: false,
    });
  });

  it("edits an item with the full object and deletes one after a second tap", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`PUT /api/v1/task-items/i1`]: () =>
        json(200, detail({ items: [{ ...pads, type: "TOOL" }, discs, wrench] })),
      [`DELETE /api/v1/task-items/i2`]: () => json(200, detail({ items: [pads, wrench] })),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    await user.click(await screen.findByRole("button", { name: "Edit “Brake pads”" }));
    let sheet = await screen.findByRole("dialog", { name: "Edit part" });
    expect(within(sheet).getByLabelText("Available")).toBeChecked();
    await user.selectOptions(within(sheet).getByLabelText("Type"), "TOOL");
    await user.click(within(sheet).getByRole("button", { name: "Save" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(api.calls(`PUT /api/v1/task-items/i1`)[0]?.body).toEqual({
      type: "TOOL",
      name: "Brake pads",
      quantity: 2,
      unitPrice: 24.5,
      url: null,
      notes: null,
      available: true,
    });

    await user.click(screen.getByRole("button", { name: "Edit “Brake discs”" }));
    sheet = await screen.findByRole("dialog", { name: "Edit part" });
    await user.click(within(sheet).getByRole("button", { name: "Delete" }));
    expect(api.calls(`DELETE /api/v1/task-items/i2`)).toEqual([]);
    await user.click(within(sheet).getByRole("button", { name: "Tap again to delete" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(screen.queryByText("Brake discs")).not.toBeInTheDocument();
  });

  it("joins at once and leaves again", async () => {
    const join = deferred();
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`POST ${TASK_ROUTE}/participants/me`]: () => join.promise,
      [`DELETE ${TASK_ROUTE}/participants/me`]: () => json(200, detail()),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const people = await screen.findByRole("region", { name: "Participants" });
    await user.click(within(people).getByRole("button", { name: "Join" }));
    expect(within(people).getByText("demo (you)")).toBeInTheDocument();
    expect(within(people).getByRole("button", { name: "Leave" })).toBeInTheDocument();

    join.release(
      json(200, detail({ participants: [friend, demo], allowedActions: ["EDIT", "LEAVE"] })),
    );
    await user.click(within(people).getByRole("button", { name: "Leave" }));
    await waitFor(() => expect(within(people).queryByText("demo (you)")).not.toBeInTheDocument());
    expect(within(people).getByRole("button", { name: "Join" })).toBeInTheDocument();
  });

  it("rolls a failed join back with a toast", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => json(200, detail()),
      [`POST ${TASK_ROUTE}/participants/me`]: () => apiError(500, "INTERNAL_ERROR"),
    });
    const user = userEvent.setup();
    renderApp(`/tasks/${TASK_ID}`);

    const people = await screen.findByRole("region", { name: "Participants" });
    await user.click(within(people).getByRole("button", { name: "Join" }));
    expect(await screen.findByText(/^Couldn't join the task\./)).toBeInTheDocument();
    expect(within(people).queryByText("demo (you)")).not.toBeInTheDocument();
    expect(within(people).getByRole("button", { name: "Join" })).toBeInTheDocument();
  });

  it("lets the owner delete the task and goes back to the car", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () =>
        json(
          200,
          detail({
            participants: [demo],
            allowedActions: ["EDIT", "DELETE"],
            project: { ...detail().project, myRole: "OWNER" },
          }),
        ),
      [`DELETE ${TASK_ROUTE}`]: () => noContent(),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/tasks/${TASK_ID}`);

    await user.click(await screen.findByRole("button", { name: "Delete task" }));
    const dialog = await screen.findByRole("alertdialog", { name: "Delete “Replace brakes”?" });
    await user.click(within(dialog).getByRole("button", { name: "Delete task" }));
    await waitFor(() => expect(router.state.location.pathname).toBe(`/projects/${PROJECT_ID}`));
    expect(router.state.location.search).toBe("?category=ENGINE");
  });

  it("is read-only when the task is completed", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () =>
        json(
          200,
          detail({
            status: "COMPLETED",
            items: [{ ...pads }, { ...discs, available: true }],
            allowedActions: [],
          }),
        ),
    });
    renderApp(`/tasks/${TASK_ID}`);

    expect(await screen.findByLabelText("Title")).toBeDisabled();
    expect(screen.getByRole("checkbox", { name: "Brake pads available" })).toBeDisabled();
    expect(screen.queryByRole("button", { name: "Add part" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /^Edit/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Join" })).not.toBeInTheDocument();
  });

  it("shows not found for unknown tasks", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET ${TASK_ROUTE}`]: () => apiError(404, "TASK_NOT_FOUND"),
    });
    renderApp(`/tasks/${TASK_ID}`);
    expect(await screen.findByText("Task not found")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Back to home" })).toHaveAttribute("href", "/");
  });
});
