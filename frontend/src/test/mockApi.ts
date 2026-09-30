import { vi } from "vitest";
import type { components } from "@/api/schema";

type Handler = (request: Request) => Response | Promise<Response>;

export interface ApiCall {
  /** e.g. "POST /api/v1/auth/login" */
  route: string;
  body: unknown;
}

export function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

export function noContent(): Response {
  return new Response(null, { status: 204 });
}

export function apiError(
  status: number,
  code: components["schemas"]["ErrorCode"],
  details: Record<string, string> | null = null,
): Response {
  return json(status, { code, message: code, details, path: "/", timestamp: "" });
}

export const demoUser: components["schemas"]["CurrentUser"] = {
  id: "11111111-1111-1111-1111-111111111111",
  username: "demo",
  email: "demo@fixbox.local",
  language: "EN",
  emailVerified: true,
  avatar: null,
};

/**
 * Replaces `fetch` with the given routes ("METHOD /path" → handler). CSRF tokens are always served;
 * unknown routes answer 404. Every non-CSRF call is recorded with its parsed JSON body.
 */
export function mockApi(routes: Record<string, Handler>) {
  const calls: ApiCall[] = [];
  vi.spyOn(globalThis, "fetch").mockImplementation(async (input, init) => {
    const request = input instanceof Request ? input : new Request(input, init);
    const route = `${request.method} ${new URL(request.url).pathname}`;
    if (route === "GET /api/v1/auth/csrf") return json(200, { token: "test-csrf" });
    const text = request.method === "GET" ? "" : await request.clone().text();
    calls.push({ route, body: text ? JSON.parse(text) : undefined });
    const handler = routes[route];
    return handler ? handler(request) : apiError(404, "NOT_FOUND");
  });
  return { calls: (route: string) => calls.filter((call) => call.route === route) };
}

/** `/auth/me` answering as logged out. */
export const loggedOut = () => apiError(401, "AUTHENTICATION_REQUIRED");
/** `/auth/me` answering as the demo user. */
export const loggedIn = () => json(200, demoUser);
