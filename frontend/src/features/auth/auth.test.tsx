import { act, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/api/client";
import { changeLanguage } from "@/i18n";
import { apiError, demoUser, json, loggedIn, loggedOut, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";
import { safeNextPath } from "./redirect";

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("route guards", () => {
  it("sends a logged-out user to /login with ?next= the requested page", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedOut });
    const { router } = renderApp("/projects/42/members?tab=links");

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/login");
    expect(router.state.location.search).toBe(
      `?next=${encodeURIComponent("/projects/42/members?tab=links")}`,
    );
  });

  it("sends a logged-in user away from /login to ?next=", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedIn });
    renderApp("/login?next=%2Fcalendar");
    expect(await screen.findByRole("heading", { name: "Calendar" })).toBeInTheDocument();
  });

  it("goes back to login when any request answers AUTHENTICATION_REQUIRED", async () => {
    mockApi({ "GET /api/v1/auth/me": loggedIn });
    const { router, queryClient } = renderApp("/calendar");
    expect(await screen.findByRole("heading", { name: "Calendar" })).toBeInTheDocument();

    await act(() =>
      queryClient
        .fetchQuery({
          queryKey: ["anything"],
          queryFn: () =>
            Promise.reject(new ApiError(401, "AUTHENTICATION_REQUIRED", "session expired")),
        })
        .catch(() => undefined),
    );

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(router.state.location.search).toBe("?next=%2Fcalendar");
  });

  it("only accepts same-app paths as next", () => {
    expect(safeNextPath("/projects/1")).toBe("/projects/1");
    expect(safeNextPath(null)).toBe("/");
    expect(safeNextPath("https://evil.test")).toBe("/");
    expect(safeNextPath("//evil.test")).toBe("/");
    expect(safeNextPath("/\\evil.test")).toBe("/");
  });
});

describe("LoginPage", () => {
  it("validates before calling the API", async () => {
    const api = mockApi({ "GET /api/v1/auth/me": loggedOut });
    const user = userEvent.setup();
    renderApp("/login");

    await user.click(await screen.findByRole("button", { name: "Log in" }));

    expect(await screen.findAllByText("This field is required.")).toHaveLength(2);
    expect(api.calls("POST /api/v1/auth/login")).toHaveLength(0);
  });

  it("shows wrong credentials", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/login": () => apiError(401, "INVALID_CREDENTIALS"),
    });
    const user = userEvent.setup();
    renderApp("/login");

    await user.type(await screen.findByLabelText("Email"), "demo@fixbox.local");
    await user.type(screen.getByLabelText("Password"), "WrongPassword1");
    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Wrong email or password.");
  });

  it("logs in and continues to ?next=", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/login": () => json(200, demoUser),
    });
    const user = userEvent.setup();
    const { router } = renderApp("/login?next=%2Fcalendar");

    await user.type(await screen.findByLabelText("Email"), "demo@fixbox.local");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("heading", { name: "Calendar" })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/calendar");
    expect(api.calls("POST /api/v1/auth/login")[0]?.body).toEqual({
      email: "demo@fixbox.local",
      password: "Password123",
    });
  });

  it("offers to resend the verification email to an unverified user", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/login": () => apiError(403, "EMAIL_NOT_VERIFIED"),
      "POST /api/v1/auth/resend-verification": noContent,
    });
    const user = userEvent.setup();
    renderApp("/login");

    await user.type(await screen.findByLabelText("Email"), "new@fixbox.local");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in" }));
    await user.click(await screen.findByRole("button", { name: "Send the link again" }));

    expect(await screen.findByText(/We sent a new verification link/)).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/resend-verification")[0]?.body).toEqual({
      email: "new@fixbox.local",
    });
  });
});

describe("RegisterPage", () => {
  async function fillAndSubmit(username: string, email: string, password: string) {
    const user = userEvent.setup();
    await user.type(await screen.findByLabelText("Username"), username);
    await user.type(screen.getByLabelText("Email"), email);
    await user.type(screen.getByLabelText("Password"), password);
    await user.click(screen.getByRole("button", { name: "Create account" }));
  }

  it("checks the username and password rules", async () => {
    const api = mockApi({ "GET /api/v1/auth/me": loggedOut });
    renderApp("/register");

    await fillAndSubmit("no spaces!", "demo@fixbox.local", "onlyletters");

    expect(
      await screen.findByText("Use 3–30 letters, numbers or underscores."),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Use 10–128 characters, with at least one letter and one number."),
    ).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/register")).toHaveLength(0);
  });

  it("shows a taken username on its field", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/register": () => apiError(409, "USERNAME_TAKEN"),
    });
    renderApp("/register");

    await fillAndSubmit("demo", "demo@fixbox.local", "Password123");

    expect(await screen.findByText("This username is already taken.")).toBeInTheDocument();
    expect(screen.getByLabelText("Username")).toHaveAttribute("aria-invalid", "true");
  });

  it("registers in the current language and asks to check the inbox", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/register": () => new Response(null, { status: 201 }),
    });
    renderApp("/register");

    await fillAndSubmit("demo", "demo@fixbox.local", "Password123");

    expect(await screen.findByRole("heading", { name: "Check your email" })).toBeInTheDocument();
    expect(screen.getByText(/demo@fixbox.local/)).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/register")[0]?.body).toEqual({
      username: "demo",
      email: "demo@fixbox.local",
      password: "Password123",
      language: "EN",
    });
  });
});

describe("VerifyEmailPage", () => {
  it("verifies the token from the link once", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/verify-email": noContent,
    });
    renderApp("/verify-email?token=abc");

    expect(await screen.findByRole("heading", { name: "Email verified" })).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/verify-email")).toEqual([
      { route: "POST /api/v1/auth/verify-email", body: { token: "abc" } },
    ]);
  });

  it("explains an expired link", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/verify-email": () => apiError(400, "INVALID_TOKEN"),
    });
    renderApp("/verify-email?token=old");
    expect(
      await screen.findByRole("heading", { name: "This link doesn't work" }),
    ).toBeInTheDocument();
  });
});

describe("ForgotPasswordPage", () => {
  it("always confirms, without saying whether the account exists", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/forgot-password": noContent,
    });
    const user = userEvent.setup();
    renderApp("/forgot-password");

    await user.type(await screen.findByLabelText("Email"), " someone@fixbox.local ");
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(
      await screen.findByText(/If there is an account for someone@fixbox.local/),
    ).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/forgot-password")[0]?.body).toEqual({
      email: "someone@fixbox.local",
    });
  });
});

describe("ResetPasswordPage", () => {
  it("requires matching passwords", async () => {
    const api = mockApi({ "GET /api/v1/auth/me": loggedOut });
    const user = userEvent.setup();
    renderApp("/reset-password?token=abc");

    await user.type(await screen.findByLabelText("New password"), "NewPassword456");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword457");
    await user.click(screen.getByRole("button", { name: "Save new password" }));

    expect(await screen.findByText("The passwords don't match.")).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/reset-password")).toHaveLength(0);
  });

  it("sets the new password with the token from the link", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/reset-password": noContent,
    });
    const user = userEvent.setup();
    renderApp("/reset-password?token=abc");

    await user.type(await screen.findByLabelText("New password"), "NewPassword456");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword456");
    await user.click(screen.getByRole("button", { name: "Save new password" }));

    expect(await screen.findByRole("heading", { name: "Password changed" })).toBeInTheDocument();
    expect(api.calls("POST /api/v1/auth/reset-password")[0]?.body).toEqual({
      token: "abc",
      newPassword: "NewPassword456",
    });
  });

  it("offers a new link when the token is invalid or missing", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/reset-password": () => apiError(400, "INVALID_TOKEN"),
    });
    const user = userEvent.setup();
    renderApp("/reset-password?token=used");

    await user.type(await screen.findByLabelText("New password"), "NewPassword456");
    await user.type(screen.getByLabelText("Repeat new password"), "NewPassword456");
    await user.click(screen.getByRole("button", { name: "Save new password" }));

    expect(await screen.findByRole("link", { name: "Request a new link" })).toHaveAttribute(
      "href",
      "/forgot-password",
    );
    await waitFor(() =>
      expect(screen.getByRole("heading", { name: "This reset link doesn't work" })).toBeVisible(),
    );
  });
});
