import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createMemoryRouter, RouterProvider } from "react-router";
import { beforeEach, describe, expect, it } from "vitest";
import { changeLanguage } from "@/i18n";
import { Providers } from "./providers";
import { routes } from "./router";

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  render(
    <Providers>
      <RouterProvider router={router} />
    </Providers>,
  );
}

describe("AppLayout", () => {
  beforeEach(async () => {
    localStorage.clear();
    document.documentElement.classList.remove("dark");
    await changeLanguage("en");
  });

  it("shows the navigation with Home active on the dashboard", () => {
    renderAt("/");
    expect(screen.getByRole("heading", { name: "My cars" })).toBeInTheDocument();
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

  it("renders auth pages without app navigation", () => {
    renderAt("/login");
    expect(screen.getByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(screen.queryByRole("navigation")).not.toBeInTheDocument();
  });

  it("shows a not-found state for unknown routes", () => {
    renderAt("/nope");
    expect(screen.getByRole("heading", { name: "Page not found" })).toBeInTheDocument();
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
