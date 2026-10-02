import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

type ProjectDetail = components["schemas"]["ProjectDetail"];
type ProjectSummary = components["schemas"]["ProjectSummary"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";

const e280: ProjectDetail = {
  id: PROJECT_ID,
  brand: "Mercedes-Benz",
  model: "E280",
  version: "Elegance",
  year: 1998,
  powerHp: 204,
  displacementCc: 2799,
  fuelType: "PETROL",
  chassis: "W210",
  bodyType: "Sedan",
  mileageKm: 250000,
  colorHex: "#1E3A8A",
  initialCost: 3500.5,
  notes: "Daily driver",
  myRole: "OWNER",
  owner: { id: "11111111-1111-1111-1111-111111111111", username: "demo", avatarThumbUrl: null },
  images: {},
  memberCount: 2,
  taskCounts: { TODO: 0, READY: 0, SCHEDULED: 0, IN_PROGRESS: 0, COMPLETED: 0 },
  costSummary: { initialCost: 3500.5, partsTotal: 0, expensesTotal: 0, totalInvested: 3500.5 },
  createdAt: "2026-10-01T10:00:00Z",
  updatedAt: "2026-10-01T10:00:00Z",
};

const civicSummary: ProjectSummary = {
  id: "33333333-3333-3333-3333-333333333333",
  brand: "Honda",
  model: "Civic",
  version: null,
  year: 1996,
  colorHex: null,
  myRole: "MEMBER",
  mainImage: null,
  openTaskCount: 0,
};

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Dashboard", () => {
  it("lists my cars and marks the ones I joined", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "GET /api/v1/projects": () =>
        json(200, [{ ...e280, mainImage: null, openTaskCount: 0 }, civicSummary]),
    });
    renderApp("/");

    const e280Link = await screen.findByRole("link", { name: /Mercedes-Benz E280/ });
    expect(e280Link).toHaveAttribute("href", `/projects/${PROJECT_ID}`);
    expect(within(e280Link).getByText("1998 · Elegance")).toBeInTheDocument();
    const civicLink = screen.getByRole("link", { name: /Honda Civic/ });
    expect(within(civicLink).getByText("Member")).toBeInTheDocument();
  });

  it("shows an empty state that leads to the create form", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedIn, "GET /api/v1/projects": () => json(200, []) });
    const user = userEvent.setup();
    const { router } = renderApp("/");

    expect(await screen.findByText("No cars yet")).toBeInTheDocument();
    await user.click(screen.getByRole("link", { name: "Add car" }));
    expect(router.state.location.pathname).toBe("/projects/new");
  });

  it("shows an error state with retry", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "GET /api/v1/projects": () => apiError(500, "INTERNAL_ERROR"),
    });
    renderApp("/");
    // Server errors are retried once before the error state shows.
    expect(
      await screen.findByRole("button", { name: "Try again" }, { timeout: 3000 }),
    ).toBeInTheDocument();
  });
});

describe("Create car", () => {
  it("validates the form before sending", async () => {
    const api = mockApi({ "GET /api/v1/auth/me": loggedIn });
    const user = userEvent.setup();
    renderApp("/projects/new");

    await user.type(await screen.findByLabelText("Year"), "1850");
    await user.type(screen.getByLabelText("Power (hp)"), "-5");
    await user.click(screen.getByRole("button", { name: "Add car" }));

    expect(await screen.findAllByText("This field is required.")).toHaveLength(2);
    expect(screen.getByText("Enter a year between 1900 and next year.")).toBeInTheDocument();
    expect(screen.getByText("Enter a whole number, 0 or more.")).toBeInTheDocument();
    expect(api.calls("POST /api/v1/projects")).toEqual([]);
  });

  it("sends the full input and opens the new car", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "POST /api/v1/projects": () => json(201, e280),
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
    });
    const user = userEvent.setup();
    const { router } = renderApp("/projects/new");

    await user.type(await screen.findByLabelText("Brand"), " Mercedes-Benz ");
    await user.type(screen.getByLabelText("Model"), "E280");
    await user.type(screen.getByLabelText("Year"), "1998");
    await user.selectOptions(screen.getByLabelText("Fuel"), "DIESEL");
    await user.type(screen.getByLabelText("Power (hp)"), "204");
    await user.type(screen.getByLabelText("Purchase price (€)"), "3500,5");
    await user.click(screen.getByRole("button", { name: "Add car" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/projects/${PROJECT_ID}`));
    expect(api.calls("POST /api/v1/projects")[0]?.body).toEqual({
      brand: "Mercedes-Benz",
      model: "E280",
      version: null,
      year: 1998,
      fuelType: "DIESEL",
      powerHp: 204,
      displacementCc: null,
      mileageKm: null,
      chassis: null,
      bodyType: null,
      colorHex: null,
      initialCost: 3500.5,
      notes: null,
    });
  });

  it("puts server validation errors on the fields", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "POST /api/v1/projects": () =>
        apiError(400, "VALIDATION_ERROR", { year: "must be between 1900 and next year" }),
    });
    const user = userEvent.setup();
    renderApp("/projects/new");

    await user.type(await screen.findByLabelText("Brand"), "Audi");
    await user.type(screen.getByLabelText("Model"), "A4");
    await user.type(screen.getByLabelText("Year"), "2000");
    await user.click(screen.getByRole("button", { name: "Add car" }));

    expect(await screen.findByText("Enter a year between 1900 and next year.")).toBeInTheDocument();
  });
});

describe("Car overview", () => {
  it("shows the car data, costs and category tabs", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/projects/${PROJECT_ID}`);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Mercedes-Benz E280" }),
    ).toBeInTheDocument();
    expect(screen.getByText("W210")).toBeInTheDocument();
    expect(screen.getByText("204 hp")).toBeInTheDocument();
    expect(screen.getByText("2 members")).toBeInTheDocument();
    expect(screen.getAllByText("€3,500.50")).toHaveLength(2);
    expect(screen.getByRole("link", { name: "Edit" })).toHaveAttribute(
      "href",
      `/projects/${PROJECT_ID}/edit`,
    );

    expect(screen.getByRole("tab", { name: "Exterior" })).toHaveAttribute("aria-selected", "true");
    await user.click(screen.getByRole("tab", { name: "Engine" }));
    expect(screen.getByRole("tab", { name: "Engine" })).toHaveAttribute("aria-selected", "true");
    expect(router.state.location.search).toBe("?category=ENGINE");
  });

  it("hides owner actions from members", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, { ...e280, myRole: "MEMBER" }),
    });
    renderApp(`/projects/${PROJECT_ID}`);
    expect(await screen.findByRole("heading", { level: 1 })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Edit" })).not.toBeInTheDocument();
  });

  it("shows not found for unknown cars and non-members", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => apiError(404, "PROJECT_NOT_FOUND"),
    });
    renderApp(`/projects/${PROJECT_ID}`);
    expect(await screen.findByText("Car not found")).toBeInTheDocument();
  });
});

describe("Edit car", () => {
  it("prefills the form (money with 2 decimals) and saves the full object", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [`PUT /api/v1/projects/${PROJECT_ID}`]: () => json(200, { ...e280, model: "E320" }),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/projects/${PROJECT_ID}/edit`);

    const model = await screen.findByLabelText("Model");
    expect(model).toHaveValue("E280");
    expect(screen.getByLabelText("Purchase price (€)")).toHaveValue("3500.50");
    expect(screen.getByText("#1E3A8A")).toBeInTheDocument();
    await user.clear(model);
    await user.type(model, "E320");
    await user.click(screen.getByRole("button", { name: "Remove" }));
    await user.click(screen.getByRole("button", { name: "Save changes" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/projects/${PROJECT_ID}`));
    expect(api.calls(`PUT /api/v1/projects/${PROJECT_ID}`)[0]?.body).toMatchObject({
      model: "E320",
      version: "Elegance",
      mileageKm: 250000,
      colorHex: null,
      initialCost: 3500.5,
      notes: "Daily driver",
    });
  });

  it("is only for the owner", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, { ...e280, myRole: "MEMBER" }),
    });
    renderApp(`/projects/${PROJECT_ID}/edit`);
    expect(await screen.findByText("Only the car's owner can do this.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Save changes" })).not.toBeInTheDocument();
  });

  it("deletes the car after confirmation", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, e280),
      [`DELETE /api/v1/projects/${PROJECT_ID}`]: noContent,
      "GET /api/v1/projects": () => json(200, []),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/projects/${PROJECT_ID}/edit`);

    await user.click(await screen.findByRole("button", { name: "Delete car" }));
    const dialog = await screen.findByRole("alertdialog", { name: "Delete Mercedes-Benz E280?" });
    await user.click(within(dialog).getByRole("button", { name: "Cancel" }));
    expect(api.calls(`DELETE /api/v1/projects/${PROJECT_ID}`)).toEqual([]);

    await user.click(screen.getByRole("button", { name: "Delete car" }));
    await user.click(
      within(await screen.findByRole("alertdialog")).getByRole("button", { name: "Delete" }),
    );

    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    expect(api.calls(`DELETE /api/v1/projects/${PROJECT_ID}`)).toHaveLength(1);
    expect(await screen.findByText("No cars yet")).toBeInTheDocument();
  });
});
