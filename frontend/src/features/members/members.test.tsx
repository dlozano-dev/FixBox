import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { components } from "@/api/schema";
import { changeLanguage } from "@/i18n";
import { apiError, demoUser, json, loggedIn, loggedOut, mockApi, noContent } from "@/test/mockApi";
import { renderApp } from "@/test/renderApp";

type Schemas = components["schemas"];

const PROJECT_ID = "22222222-2222-2222-2222-222222222222";
const FRIEND_ID = "44444444-4444-4444-4444-444444444444";
const OWNER_ID = "55555555-5555-5555-5555-555555555555";
const TOKEN = "abc_DEF-123";
const MEMBERS_PATH = `/api/v1/projects/${PROJECT_ID}/members`;
const INVITATIONS_PATH = `/api/v1/projects/${PROJECT_ID}/invitations`;

function car(myRole: "OWNER" | "MEMBER"): Schemas["ProjectDetail"] {
  return {
    id: PROJECT_ID,
    brand: "Mercedes-Benz",
    model: "E280",
    version: null,
    year: 1998,
    fuelType: "PETROL",
    colorHex: null,
    initialCost: null,
    notes: null,
    myRole,
    owner: { id: OWNER_ID, username: "owner", avatarThumbUrl: null },
    images: {},
    memberCount: 2,
    taskCounts: { TODO: 0, READY: 0, SCHEDULED: 0, IN_PROGRESS: 0, COMPLETED: 0 },
    costSummary: { initialCost: 0, partsTotal: 0, expensesTotal: 0, totalInvested: 0 },
    createdAt: "2026-10-01T10:00:00Z",
    updatedAt: "2026-10-01T10:00:00Z",
  };
}

const ownerAndFriend = (ownerId: string): Schemas["ProjectMember"][] => [
  {
    user: {
      id: ownerId,
      username: ownerId === demoUser.id ? "demo" : "owner",
      avatarThumbUrl: null,
    },
    role: "OWNER",
    joinedAt: "2026-09-01T10:00:00Z",
  },
  {
    user: { id: FRIEND_ID, username: "friend", avatarThumbUrl: null },
    role: "MEMBER",
    joinedAt: "2026-09-20T10:00:00Z",
  },
];

const preview = (alreadyMember: boolean | null): Schemas["InvitationPreview"] => ({
  project: { brand: "Honda", model: "Civic", year: 1996, mainImageThumbUrl: null },
  owner: { username: "owner" },
  expiresAt: "2026-10-08T10:00:00Z",
  alreadyMember,
});

beforeEach(async () => {
  localStorage.clear();
  await changeLanguage("en");
});

afterEach(() => {
  vi.restoreAllMocks();
});

describe("Members page (owner)", () => {
  it("lists members and removes one after confirming", async () => {
    let members = ownerAndFriend(demoUser.id);
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("OWNER")),
      [`GET ${MEMBERS_PATH}`]: () => json(200, members),
      [`GET ${INVITATIONS_PATH}`]: () => json(200, []),
      [`DELETE ${MEMBERS_PATH}/${FRIEND_ID}`]: () => {
        members = members.slice(0, 1);
        return noContent();
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/members`);

    expect(await screen.findByText("friend")).toBeInTheDocument();
    expect(screen.getByText("(you)")).toBeInTheDocument();
    expect(screen.getByText("No active links.")).toBeInTheDocument();
    // The owner's own row has no remove button, and an owner can't leave.
    expect(screen.getAllByRole("button", { name: /Remove/ })).toHaveLength(1);
    expect(screen.queryByRole("button", { name: "Leave car" })).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Remove friend" }));
    const dialog = await screen.findByRole("alertdialog");
    await user.click(within(dialog).getByRole("button", { name: "Remove" }));

    await waitFor(() => expect(screen.queryByText("friend")).not.toBeInTheDocument());
    expect(api.calls(`DELETE ${MEMBERS_PATH}/${FRIEND_ID}`)).toHaveLength(1);
  });

  it("creates a link, copies it, and revokes an active one", async () => {
    let invitations: Schemas["InvitationSummary"][] = [];
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("OWNER")),
      [`GET ${MEMBERS_PATH}`]: () => json(200, ownerAndFriend(demoUser.id)),
      [`GET ${INVITATIONS_PATH}`]: () => json(200, invitations),
      [`POST ${INVITATIONS_PATH}`]: () => {
        invitations = [
          { id: "inv-1", createdAt: "2026-10-01T10:00:00Z", expiresAt: "2026-10-08T10:00:00Z" },
        ];
        return json(201, {
          id: "inv-1",
          url: `http://localhost:5173/invite/${TOKEN}`,
          expiresAt: "2026-10-08T10:00:00Z",
        });
      },
      [`DELETE ${INVITATIONS_PATH}/inv-1`]: () => {
        invitations = [];
        return noContent();
      },
    });
    const user = userEvent.setup();
    renderApp(`/projects/${PROJECT_ID}/members`);

    await user.click(await screen.findByRole("button", { name: "Create invitation link" }));
    const link = await screen.findByRole("textbox", { name: "Invitation link" });
    expect(link).toHaveValue(`http://localhost:5173/invite/${TOKEN}`);
    // jsdom has no Web Share API, so only Copy is offered.
    expect(screen.queryByRole("button", { name: "Share" })).not.toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Copy link" }));
    expect(await screen.findByRole("button", { name: "Copied" })).toBeInTheDocument();
    expect(await navigator.clipboard.readText()).toBe(`http://localhost:5173/invite/${TOKEN}`);

    expect(await screen.findByText("Created Oct 1, 2026")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Revoke link created Oct 1, 2026" }));
    const dialog = await screen.findByRole("alertdialog");
    await user.click(within(dialog).getByRole("button", { name: "Revoke" }));

    expect(await screen.findByText("No active links.")).toBeInTheDocument();
    expect(api.calls(`DELETE ${INVITATIONS_PATH}/inv-1`)).toHaveLength(1);
  });
});

describe("Members page (member)", () => {
  it("shows no owner tools and leaves the car", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("MEMBER")),
      [`GET ${MEMBERS_PATH}`]: () =>
        json(200, [
          ownerAndFriend(OWNER_ID)[0],
          { ...ownerAndFriend(OWNER_ID)[1], user: { ...demoUser, avatarThumbUrl: null } },
        ]),
      "GET /api/v1/projects": () => json(200, []),
      [`POST /api/v1/projects/${PROJECT_ID}/leave`]: () => noContent(),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/projects/${PROJECT_ID}/members`);

    expect(await screen.findByText("owner")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Remove/ })).not.toBeInTheDocument();
    expect(screen.queryByText("Invitation links")).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Leave car" }));
    const dialog = await screen.findByRole("alertdialog");
    expect(within(dialog).getByText("Leave Mercedes-Benz E280?")).toBeInTheDocument();
    await user.click(within(dialog).getByRole("button", { name: "Leave" }));

    await waitFor(() => expect(router.state.location.pathname).toBe("/"));
    expect(api.calls(`POST /api/v1/projects/${PROJECT_ID}/leave`)).toHaveLength(1);
    expect(api.calls(`GET ${INVITATIONS_PATH}`)).toHaveLength(0);
  });
});

describe("Invite page", () => {
  it("asks a logged-out visitor to log in and come back", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      [`GET /api/v1/invitations/${TOKEN}`]: () => json(200, preview(null)),
    });
    renderApp(`/invite/${TOKEN}`);

    expect(await screen.findByText("Honda Civic")).toBeInTheDocument();
    expect(screen.getByText("owner invited you to work on this car.")).toBeInTheDocument();
    const next = encodeURIComponent(`/invite/${TOKEN}`);
    expect(screen.getByRole("link", { name: "Log in" })).toHaveAttribute(
      "href",
      `/login?next=${next}`,
    );
    expect(screen.getByRole("link", { name: "Create account" })).toHaveAttribute(
      "href",
      `/register?next=${next}`,
    );
  });

  it("returns to the invitation after logging in", async () => {
    let session = false;
    mockApi({
      "GET /api/v1/auth/me": () => (session ? loggedIn() : loggedOut()),
      "POST /api/v1/auth/login": () => {
        session = true;
        return json(200, demoUser);
      },
      [`GET /api/v1/invitations/${TOKEN}`]: () => json(200, preview(session ? false : null)),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/invite/${TOKEN}`);

    await user.click(await screen.findByRole("link", { name: "Log in" }));
    await user.type(await screen.findByLabelText("Email"), "demo@fixbox.local");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Log in" }));

    expect(await screen.findByRole("button", { name: "Join car" })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe(`/invite/${TOKEN}`);
  });

  it("joins the car and opens it", async () => {
    const api = mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/invitations/${TOKEN}`]: () => json(200, preview(false)),
      [`POST /api/v1/invitations/${TOKEN}/accept`]: () => json(200, { projectId: PROJECT_ID }),
      [`GET /api/v1/projects/${PROJECT_ID}`]: () => json(200, car("MEMBER")),
    });
    const user = userEvent.setup();
    const { router } = renderApp(`/invite/${TOKEN}`);

    expect(await screen.findByText("Join this car?")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Join car" }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/projects/${PROJECT_ID}`));
    expect(api.calls(`POST /api/v1/invitations/${TOKEN}/accept`)).toHaveLength(1);
  });

  it("tells a member they already joined", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedIn,
      [`GET /api/v1/invitations/${TOKEN}`]: () => json(200, preview(true)),
    });
    renderApp(`/invite/${TOKEN}`);

    expect(await screen.findByText("You're already a member of this car.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Open car" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Join car" })).not.toBeInTheDocument();
  });

  it.each([
    ["INVITATION_EXPIRED", 422, "Invitation expired"],
    ["INVITATION_REVOKED", 422, "Invitation revoked"],
    ["INVITATION_NOT_FOUND", 404, "Invitation not found"],
  ] as const)("explains a %s link", async (code, status, title) => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      [`GET /api/v1/invitations/${TOKEN}`]: () => apiError(status, code),
    });
    renderApp(`/invite/${TOKEN}`);

    expect(await screen.findByRole("heading", { name: title })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Back to home" })).toBeInTheDocument();
  });
});

describe("Register with ?next=", () => {
  it("keeps next on the login link after signing up", async () => {
    mockApi({
      "GET /api/v1/auth/me": loggedOut,
      "POST /api/v1/auth/register": () => new Response(null, { status: 201 }),
    });
    const user = userEvent.setup();
    const next = encodeURIComponent(`/invite/${TOKEN}`);
    renderApp(`/register?next=${next}`);

    await user.type(await screen.findByLabelText("Username"), "newfriend");
    await user.type(screen.getByLabelText("Email"), "new@fixbox.local");
    await user.type(screen.getByLabelText("Password"), "Password123");
    await user.click(screen.getByRole("button", { name: "Create account" }));

    expect(await screen.findByRole("link", { name: "Go to login" })).toHaveAttribute(
      "href",
      `/login?next=${next}`,
    );
  });
});
