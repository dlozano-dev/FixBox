import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { changeLanguage } from "@/i18n";
import { loggedIn, loggedOut, mockApi } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

const renderAt = renderApp;

describe("AppLayout", () => {
  beforeEach(async () => {
    localStorage.clear();
    document.documentElement.classList.remove("dark");
    await changeLanguage("en");
    mockApi({ "GET /api/v1/auth/me": loggedIn });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("shows the navigation with Home active on the dashboard", async () => {
    renderAt("/");
    expect(await screen.findByRole("heading", { name: "My cars" })).toBeInTheDocument();
    const homeLinks = screen.getAllByRole("link", { name: "Home" });
    expect(homeLinks).toHaveLength(2); // sidebar + bottom nav
    homeLinks.forEach((link) => expect(link).toHaveAttribute("aria-current", "page"));
  });

  it("keeps Home active inside a car", async () => {
    renderAt("/projects/42/members");
    expect(await screen.findByRole("heading", { name: "Members" })).toBeInTheDocument();
    screen
      .getAllByRole("link", { name: "Home" })
      .forEach((link) => expect(link).toHaveAttribute("aria-current", "page"));
  });

  it("renders auth pages without app navigation", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedOut });
    renderAt("/login");
    expect(await screen.findByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(screen.queryByRole("navigation")).not.toBeInTheDocument();
  });

  it("shows a not-found state for unknown routes", async () => {
    renderAt("/nope");
    expect(await screen.findByRole("heading", { name: "Page not found" })).toBeInTheDocument();
  });

  it("switches theme and language from /me", async () => {
    const user = userEvent.setup();
    renderAt("/me");
    await user.click(await screen.findByRole("button", { name: "Dark" }));
    expect(document.documentElement).toHaveClass("dark");
    expect(localStorage.getItem("fixbox.theme")).toBe("dark");

    await user.click(screen.getByRole("button", { name: "Español" }));
    expect(await screen.findByRole("heading", { name: "Yo" })).toBeInTheDocument();
    expect(document.documentElement.lang).toBe("es");
    expect(localStorage.getItem("fixbox.language")).toBe("es");
  });
});
