import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { changeLanguage } from "@/i18n";
import { apiError, demoUser, json, loggedIn, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("ProfilePage", () => {
  it("shows the logged-in user", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedIn });
    renderApp("/me");
    expect(await screen.findByText("demo")).toBeInTheDocument();
    expect(screen.getByText("demo@fixbox.local")).toBeInTheDocument();
  });

  it("switches the language and saves it on the server", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "PUT /api/v1/users/me/settings": () => json(200, { ...demoUser, language: "ES" }),
    });
    const user = userEvent.setup();
    const { queryClient } = renderApp("/me");

    await user.click(await screen.findByRole("button", { name: "Español" }));

    expect(await screen.findByRole("heading", { name: "Yo" })).toBeInTheDocument();
    expect(document.documentElement.lang).toBe("es");
    expect(localStorage.getItem("fixbox.language")).toBe("es");
    expect(api.calls("PUT /api/v1/users/me/settings")).toEqual([
      { route: "PUT /api/v1/users/me/settings", body: { language: "ES" } },
    ]);
    await waitFor(() => expect(queryClient.getQueryData(["me"])).toMatchObject({ language: "ES" }));
  });

  it("goes back to the previous language when saving fails", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "PUT /api/v1/users/me/settings": () => apiError(500, "INTERNAL_ERROR"),
    });
    const user = userEvent.setup();
    renderApp("/me");

    await user.click(await screen.findByRole("button", { name: "Español" }));

    expect(
      await screen.findByText("Couldn't save your language. Please try again."),
    ).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Me" })).toBeInTheDocument();
  });

  it("changes the password and clears the form", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "POST /api/v1/auth/change-password": noContent,
    });
    const user = userEvent.setup();
    renderApp("/me");

    await user.type(await screen.findByLabelText("Current password"), "Password123");
    await user.type(screen.getByLabelText("New password"), "NewPassword456");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword456");
    await user.click(screen.getByRole("button", { name: "Change password" }));

    expect(
      await screen.findByText("Password changed. Your other sessions were logged out."),
    ).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/change-password")[0]?.body).toEqual({
      currentPassword: "Password123",
      newPassword: "NewPassword456",
    });
    expect(screen.getByLabelText("Current password")).toHaveValue("");
  });

  it("validates before calling the API", async () => {
    const api = mockApi({ "GET /api/v1/auth/me": loggedIn });
    const user = userEvent.setup();
    renderApp("/me");

    await user.type(await screen.findByLabelText("New password"), "short");
    await user.type(screen.getByLabelText("Repeat new password"), "other");
    await user.click(screen.getByRole("button", { name: "Change password" }));

    expect(await screen.findByText("This field is required.")).toBeInTheDocument();
    expect(
      screen.getByText("Use 10–128 characters, with at least one letter and one number."),
    ).toBeInTheDocument();
    expect(screen.getByText("The passwords don't match.")).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/change-password")).toHaveLength(0);
  });

  it("shows a wrong current password on its field", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      "POST /api/v1/auth/change-password": () => apiError(400, "CURRENT_PASSWORD_INVALID"),
    });
    const user = userEvent.setup();
    renderApp("/me");

    await user.type(await screen.findByLabelText("Current password"), "WrongPassword1");
    await user.type(screen.getByLabelText("New password"), "NewPassword456");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword456");
    await user.click(screen.getByRole("button", { name: "Change password" }));

    expect(await screen.findByText("Your current password is wrong.")).toBeInTheDocument();
    expect(screen.getByLabelText("Current password")).toHaveAttribute("aria-invalid", "true");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });
});
