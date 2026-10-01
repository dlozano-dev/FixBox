import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { json, loggedIn, mockApi } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

type CalendarEvent = components["schemas"]["CalendarEvent"];
type ProjectDetail = components["schemas"]["ProjectDetail"];

const E280_ID = "22222222-2222-2222-2222-222222222222";
const e280 = { id: E280_ID, brand: "Mercedes-Benz", model: "E280", colorHex: "#1E3A8A" };
const civic = { id: "33333333-3333-3333-3333-333333333333", brand: "Honda", model: "Civic" };

function event(
  taskId: string,
  title: string,
  start: Date,
  project: CalendarEvent["project"] = e280,
): CalendarEvent {
  return {
    taskId,
    title,
    status: "SCHEDULED",
    category: "ENGINE",
    startAt: start.toISOString(),
    durationMinutes: 120,
    project,
  };
}

const sparkPlugs = event("t-1", "Replace spark plugs", new Date(2026, 9, 5, 10));
const headlights = event("t-2", "Polish headlights", new Date(2026, 9, 7, 16), civic);
const gearKnob = event("t-3", "Fix the gear knob", new Date(2026, 10, 3, 9));

/** Answers with the events starting in `[from, to)` and records every requested range. */
function calendarRoute(events: CalendarEvent[]) {
  const ranges: { from: string; to: string }[] = [];
  const handler = (request: Request) => {
    const params = new URL(request.url).searchParams;
    const range = { from: params.get("from") ?? "", to: params.get("to") ?? "" };
    ranges.push(range);
    const inRange = (e: CalendarEvent) => {
      const start = new Date(e.startAt).getTime();
      return start >= new Date(range.from).getTime() && start < new Date(range.to).getTime();
    };
    return json(200, events.filter(inRange));
  };
  return { handler, ranges };
}

const iso = (year: number, month: number, day: number) => new Date(year, month, day).toISOString();

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Calendar", () => {
  it("loads the visible month and lists the selected day's tasks", async () => {
    const calendar = calendarRoute([sparkPlugs, headlights, gearKnob]);
    mockApi({ "GET /api/v1/auth/me": loggedIn, "GET /api/v1/calendar": calendar.handler });
    const user = userEvent.setup();
    const { router } = renderApp("/calendar?view=month&date=2026-10-05");

    expect(await screen.findByRole("heading", { name: "October 2026" })).toBeInTheDocument();
    const day = await screen.findByRole("button", { name: /October 5, 1 task$/ });
    expect(day).toHaveAttribute("aria-pressed", "true");
    expect(calendar.ranges[0]).toEqual({ from: iso(2026, 8, 28), to: iso(2026, 10, 2) });

    const selectedDay = screen.getByRole("region", { name: /October 5/ });
    const card = within(selectedDay).getByRole("link", { name: /Replace spark plugs/ });
    expect(card).toHaveAttribute("href", "/tasks/t-1");
    expect(card).toHaveTextContent("Mercedes-Benz E280");

    await user.click(screen.getByRole("button", { name: /October 7, 1 task$/ }));
    expect(router.state.location.search).toContain("date=2026-10-07");
    const otherDay = screen.getByRole("region", { name: /October 7/ });
    expect(within(otherDay).getByRole("link", { name: /Polish headlights/ })).toHaveAttribute(
      "href",
      "/tasks/t-2",
    );

    await user.click(screen.getByRole("button", { name: /October 8, 0 tasks$/ }));
    expect(screen.getByText("Nothing scheduled")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Next month" }));
    expect(await screen.findByRole("heading", { name: "November 2026" })).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: /November 3, 1 task$/ })).toBeInTheDocument();
    expect(calendar.ranges.at(-1)).toEqual({ from: iso(2026, 9, 26), to: iso(2026, 11, 7) });
  });

  it("shows a week as an agenda", async () => {
    const calendar = calendarRoute([sparkPlugs, headlights]);
    mockApi({ "GET /api/v1/auth/me": loggedIn, "GET /api/v1/calendar": calendar.handler });
    const user = userEvent.setup();
    const { router } = renderApp("/calendar?date=2026-10-05");

    await screen.findByRole("button", { name: /October 5, 1 task$/ });
    await user.click(screen.getByRole("button", { name: "Week" }));
    expect(router.state.location.search).toContain("view=week");

    expect(await screen.findByRole("link", { name: /Polish headlights/ })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Replace spark plugs/ })).toBeInTheDocument();
    expect(screen.getAllByText("Nothing scheduled")).toHaveLength(5);
    expect(calendar.ranges.at(-1)).toEqual({ from: iso(2026, 9, 5), to: iso(2026, 9, 12) });
  });

  it("shows a retry when the calendar fails to load", async () => {
    let fail = true;
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "GET /api/v1/calendar": () => (fail ? json(500, {}) : json(200, [sparkPlugs])),
    });
    const user = userEvent.setup();
    renderApp("/calendar?date=2026-10-05");

    const retry = await screen.findByRole("button", { name: "Try again" }, { timeout: 5000 });
    fail = false;
    await user.click(retry);
    expect(await screen.findByRole("button", { name: /October 5, 1 task$/ })).toBeInTheDocument();
  });
});

describe("Car calendar", () => {
  it("loads only the car's tasks", async () => {
    const calendar = calendarRoute([sparkPlugs]);
    const project = { ...e280, year: 1998, myRole: "OWNER" } as ProjectDetail;
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${E280_ID}`]: () => json(200, project),
      [`GET /api/v1/projects/${E280_ID}/calendar`]: calendar.handler,
    });
    renderApp(`/projects/${E280_ID}/calendar?date=2026-10-05`);

    expect(await screen.findByRole("link", { name: /Mercedes-Benz E280/ })).toHaveAttribute(
      "href",
      `/projects/${E280_ID}`,
    );
    await screen.findByRole("button", { name: /October 5, 1 task$/ });
    const selectedDay = screen.getByRole("region", { name: /October 5/ });
    const card = within(selectedDay).getByRole("link", { name: /Replace spark plugs/ });
    expect(card).not.toHaveTextContent("Mercedes-Benz");
    expect(api.calls("GET /api/v1/calendar")).toHaveLength(0);
  });
});

describe("Dashboard upcoming", () => {
  const projects = () =>
    json(200, [
      { ...e280, version: null, year: 1998, myRole: "OWNER", mainImage: null, openTaskCount: 1 },
    ]);

  it("lists the tasks of the next 14 days", async () => {
    const soon = new Date();
    soon.setDate(soon.getDate() + 2);
    const calendar = calendarRoute([event("t-9", "Change the oil", soon)]);
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "GET /api/v1/projects": projects,
      "GET /api/v1/calendar": calendar.handler,
    });
    renderApp("/");

    const upcoming = await screen.findByRole("region", { name: "Upcoming" });
    expect(await within(upcoming).findByRole("link", { name: /Change the oil/ })).toHaveAttribute(
      "href",
      "/tasks/t-9",
    );
    const today = new Date();
    expect(calendar.ranges[0]).toEqual({
      from: iso(today.getFullYear(), today.getMonth(), today.getDate()),
      to: iso(today.getFullYear(), today.getMonth(), today.getDate() + 14),
    });
    expect(within(upcoming).getByRole("link", { name: "Calendar" })).toHaveAttribute(
      "href",
      "/calendar",
    );
  });

  it("says when nothing is scheduled", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "GET /api/v1/projects": projects,
      "GET /api/v1/calendar": () => json(200, []),
    });
    renderApp("/");

    expect(await screen.findByText("Nothing scheduled for the next 14 days.")).toBeInTheDocument();
  });
});
