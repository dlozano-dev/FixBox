import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, demoUser, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";
import { emptyExpenseForm, toExpenseInput } from "./schemas";

type Schemas = components["schemas"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";
const OWNER_ID = "55555555-5555-5555-5555-555555555555";
const EXPENSES_PATH = `/api/v1/projects/${PROJECT_ID}/expenses`;
const demo = { id: demoUser.id, username: "demo", avatarThumbUrl: null };

function car(
  myRole: "OWNER" | "MEMBER",
  expensesTotal = 0,
  partsTotal = 0,
): Schemas["ProjectDetail"] {
  return {
    id: PROJECT_ID,
    brand: "Mercedes-Benz",
    model: "E280",
    version: null,
    year: 1998,
    fuelType: "PETROL",
    colorHex: null,
    initialCost: 3000,
    notes: null,
    myRole,
    owner: myRole === "OWNER" ? demo : { id: OWNER_ID, username: "owner", avatarThumbUrl: null },
    images: {},
    memberCount: 2,
    taskCounts: { TODO: 0, READY: 0, SCHEDULED: 0, IN_PROGRESS: 0, COMPLETED: 0 },
    costSummary: {
      initialCost: 3000,
      partsTotal,
      expensesTotal,
      totalInvested: 3000 + partsTotal + expensesTotal,
    },
    createdAt: "2026-10-01T10:00:00Z",
    updatedAt: "2026-10-01T10:00:00Z",
  };
}

function expense(id: string, description: string, overrides: Partial<Schemas["Expense"]> = {}) {
  return {
    id,
    description,
    amount: 25,
    expenseDate: "2026-09-20",
    notes: null,
    taskId: null,
    task: null,
    createdBy: demo,
    createdAt: "2026-09-20T10:00:00Z",
    ...overrides,
  } satisfies Schemas["Expense"];
}

function page(items: Schemas["Expense"][], pageIndex = 0, totalPages = 1) {
  return { items, page: pageIndex, size: 20, totalItems: items.length, totalPages };
}

const belt: Schemas["TaskSummary"] = {
  id: "t1",
  projectId: PROJECT_ID,
  category: "ENGINE",
  title: "Timing belt",
  priority: "HIGH",
  status: "COMPLETED",
  sortOrder: 0,
  itemCount: 0,
  availableItemCount: 0,
  participants: [demo],
  scheduledStartAt: null,
  scheduledDurationMinutes: null,
};

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Expenses page (owner)", () => {
  it("shows the cost summary and adds an expense linked to a task", async () => {
    let expenses: Schemas["Expense"][] = [];
    let total = 0;
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("OWNER", total)),
      [`GET ${EXPENSES_PATH}`]: () => json(200, page(expenses)),
      [`GET /api/v1/projects/${PROJECT_ID}/tasks`]: () =>
        json(200, { items: [belt], page: 0, size: 100, totalItems: 1, totalPages: 1 }),
      [`POST ${EXPENSES_PATH}`]: () => {
        expenses = [
          expense("e1", "Timing belt kit", {
            amount: 89.9,
            taskId: belt.id,
            task: { id: belt.id, title: belt.title },
          }),
        ];
        total = 89.9;
        return json(201, expenses[0]);
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/expenses`);

    expect(await screen.findByText(/No expenses yet/)).toBeInTheDocument();
    // Purchase price and total invested.
    expect(screen.getAllByText("€3,000.00", { selector: "dd" })).toHaveLength(2);

    await user.click(screen.getByRole("button", { name: "Add expense" }));
    const dialog = await screen.findByRole("dialog");
    await user.type(within(dialog).getByLabelText("Description"), "Timing belt kit");
    await user.type(within(dialog).getByLabelText("Amount (€)"), "89,90");
    await user.clear(within(dialog).getByLabelText("Date"));
    await user.type(within(dialog).getByLabelText("Date"), "2026-09-28");
    const taskSelect = within(dialog).getByLabelText("Task");
    await within(taskSelect).findByRole("option", { name: "Timing belt" });
    await user.selectOptions(taskSelect, "Timing belt");
    await user.click(within(dialog).getByRole("button", { name: "Add" }));

    expect(await screen.findByText("Timing belt kit")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Timing belt" })).toHaveAttribute("href", "/tasks/t1");
    expect(await screen.findByText("€3,089.90", { selector: "dd" })).toBeInTheDocument();
    expect(api.calls(`POST ${EXPENSES_PATH}`)[0]?.body).toEqual({
      description: "Timing belt kit",
      amount: 89.9,
      expenseDate: "2026-09-28",
      taskId: "t1",
      notes: null,
    });
  });

  it("edits an expense, shows a task error from the server, and deletes after a second tap", async () => {
    let expenses = [
      expense("e1", "Oil", { task: { id: belt.id, title: belt.title }, taskId: belt.id }),
    ];
    let putCount = 0;
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("OWNER", 25)),
      [`GET ${EXPENSES_PATH}`]: () => json(200, page(expenses)),
      [`GET /api/v1/projects/${PROJECT_ID}/tasks`]: () =>
        json(200, { items: [], page: 0, size: 100, totalItems: 0, totalPages: 0 }),
      "PUT /api/v1/expenses/e1": () => {
        putCount += 1;
        return putCount === 1
          ? apiError(400, "VALIDATION_ERROR", { taskId: "unknown task" })
          : json(200, expenses[0]);
      },
      "DELETE /api/v1/expenses/e1": () => {
        expenses = [];
        return noContent();
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/expenses`);

    await user.click(await screen.findByRole("button", { name: "Edit “Oil”" }));
    const dialog = await screen.findByRole("dialog");
    // The linked task stays selected even though it is no longer in the car's task list.
    expect(within(dialog).getByLabelText("Task")).toHaveValue("t1");
    await user.click(within(dialog).getByRole("button", { name: "Save" }));
    expect(
      await within(dialog).findByText("This task doesn't belong to this car anymore."),
    ).toBeInTheDocument();
    expect(api.calls("PUT /api/v1/expenses/e1")[0]?.body).toMatchObject({ taskId: "t1" });

    await user.click(within(dialog).getByRole("button", { name: "Delete" }));
    expect(api.calls("DELETE /api/v1/expenses/e1")).toHaveLength(0);
    await user.click(within(dialog).getByRole("button", { name: "Tap again to delete" }));
    expect(await screen.findByText(/No expenses yet/)).toBeInTheDocument();
    expect(api.calls("DELETE /api/v1/expenses/e1")).toHaveLength(1);
  });

  it("loads more expenses page by page", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("OWNER", 50)),
      [`GET ${EXPENSES_PATH}`]: (request) =>
        new URL(request.url).searchParams.get("page") === "1"
          ? json(200, page([expense("e2", "Brake pads")], 1, 2))
          : json(200, page([expense("e1", "Wipers")], 0, 2)),
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/expenses`);

    expect(await screen.findByText("Wipers")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Load more" }));
    expect(await screen.findByText("Brake pads")).toBeInTheDocument();
    expect(screen.getByText("Wipers")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Load more" })).not.toBeInTheDocument();
  });
});

describe("Expenses page (member)", () => {
  it("is read-only and shows the parts of completed tasks in the total", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("MEMBER", 25, 40.5)),
      [`GET ${EXPENSES_PATH}`]: () => json(200, page([expense("e1", "Oil")])),
    });
    renderApp(`/projects/${PROJECT_ID}/expenses`);

    expect(await screen.findByText("Oil")).toBeInTheDocument();
    expect(screen.getByText("Parts (completed tasks)")).toBeInTheDocument();
    expect(screen.getByText("€40.50", { selector: "dd" })).toBeInTheDocument();
    expect(screen.getByText("€3,065.50", { selector: "dd" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Add expense" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Edit “Oil”" })).not.toBeInTheDocument();
  });
});

describe("Car overview", () => {
  it("links to the expenses page", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("MEMBER")),
      [`GET /api/v1/projects/${PROJECT_ID}/tasks`]: () =>
        json(200, { items: [], page: 0, size: 100, totalItems: 0, totalPages: 0 }),
    });
    renderApp(`/projects/${PROJECT_ID}`);

    await waitFor(() =>
      expect(screen.getByRole("link", { name: "View expenses" })).toHaveAttribute(
        "href",
        `/projects/${PROJECT_ID}/expenses`,
      ),
    );
  });
});

describe("expense form", () => {
  it("turns form values into the API body", () => {
    const values = {
      ...emptyExpenseForm(new Date(2026, 9, 1)),
      description: "  Oil  ",
      amount: "12,5",
    };
    expect(values.expenseDate).toBe("2026-10-01");
    expect(toExpenseInput(values)).toEqual({
      description: "Oil",
      amount: 12.5,
      expenseDate: "2026-10-01",
      taskId: null,
      notes: null,
    });
  });
});
