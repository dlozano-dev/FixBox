import { ApiError, createApiClient, unwrap } from "./client";

/** A tiny spec in the shape openapi-typescript generates, so the client can be tested before real endpoints exist. */
interface TestPaths {
  "/api/v1/things": {
    parameters: { query?: never; header?: never; path?: never; cookie?: never };
    get: {
      parameters: { query?: never; header?: never; path?: never; cookie?: never };
      requestBody?: never;
      responses: {
        200: { headers: { [name: string]: unknown }; content: { "application/json": Thing[] } };
      };
    };
    post: {
      parameters: { query?: never; header?: never; path?: never; cookie?: never };
      requestBody: { content: { "application/json": Thing } };
      responses: {
        201: { headers: { [name: string]: unknown }; content: { "application/json": Thing } };
      };
    };
  };
}
interface Thing {
  name: string;
}

const BASE_URL = "http://api.test";

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function error(status: number, code: string, details: Record<string, string> | null = null) {
  return json(status, { code, message: `${code} message`, details, path: "/", timestamp: "" });
}

/** Mocked fetch: hands out CSRF tokens in order and answers /things with the given responses. */
function setup(thingResponses: Array<() => Response>, tokens = ["token-1", "token-2"]) {
  const requests: Request[] = [];
  const bodies: string[] = [];
  let tokenIndex = 0;
  const fetch = vi.fn(async (request: Request) => {
    requests.push(request);
    bodies.push(await request.clone().text());
    if (request.url === `${BASE_URL}/api/v1/auth/csrf`) {
      return json(200, { token: tokens[tokenIndex++] });
    }
    const next = thingResponses.shift();
    if (!next) throw new Error(`Unexpected request ${request.method} ${request.url}`);
    return next();
  });
  const { client, resetCsrfToken } = createApiClient<TestPaths>({ baseUrl: BASE_URL, fetch });
  const thingRequests = () => requests.filter((r) => r.url.endsWith("/things"));
  const csrfRequests = () => requests.filter((r) => r.url.endsWith("/auth/csrf"));
  return { client, resetCsrfToken, requests, bodies, thingRequests, csrfRequests };
}

describe("api client", () => {
  it("sends GET with credentials and without a CSRF token", async () => {
    const t = setup([() => json(200, [{ name: "wheel" }])]);

    const data = await unwrap(t.client.GET("/api/v1/things"));

    expect(data).toEqual([{ name: "wheel" }]);
    expect(t.requests).toHaveLength(1);
    expect(t.requests[0]?.credentials).toBe("include");
    expect(t.requests[0]?.headers.has("X-XSRF-TOKEN")).toBe(false);
  });

  it("fetches the CSRF token once and sends it on every mutation", async () => {
    const t = setup([() => json(201, { name: "a" }), () => json(201, { name: "b" })]);

    await unwrap(t.client.POST("/api/v1/things", { body: { name: "a" } }));
    await unwrap(t.client.POST("/api/v1/things", { body: { name: "b" } }));

    expect(t.csrfRequests()).toHaveLength(1);
    expect(t.csrfRequests()[0]?.credentials).toBe("include");
    for (const request of t.thingRequests()) {
      expect(request.headers.get("X-XSRF-TOKEN")).toBe("token-1");
    }
  });

  it("refetches the token and retries once on CSRF_INVALID", async () => {
    const t = setup([() => error(403, "CSRF_INVALID"), () => json(201, { name: "a" })]);

    const data = await unwrap(t.client.POST("/api/v1/things", { body: { name: "a" } }));

    expect(data).toEqual({ name: "a" });
    expect(t.csrfRequests()).toHaveLength(2);
    const [first, retry] = t.thingRequests();
    expect(first?.headers.get("X-XSRF-TOKEN")).toBe("token-1");
    expect(retry?.headers.get("X-XSRF-TOKEN")).toBe("token-2");
    // The retry carries the same body.
    const thingBodies = t.bodies.filter((_, i) => t.requests[i]?.url.endsWith("/things"));
    expect(thingBodies).toEqual(['{"name":"a"}', '{"name":"a"}']);
  });

  it("gives up after one retry", async () => {
    const t = setup([() => error(403, "CSRF_INVALID"), () => error(403, "CSRF_INVALID")]);

    await expect(
      unwrap(t.client.POST("/api/v1/things", { body: { name: "a" } })),
    ).rejects.toMatchObject({
      status: 403,
      code: "CSRF_INVALID",
    });
    expect(t.thingRequests()).toHaveLength(2);
  });

  it("does not retry other 403 errors", async () => {
    const t = setup([() => error(403, "PROJECT_OWNER_REQUIRED")]);

    await expect(
      unwrap(t.client.POST("/api/v1/things", { body: { name: "a" } })),
    ).rejects.toMatchObject({
      code: "PROJECT_OWNER_REQUIRED",
    });
    expect(t.thingRequests()).toHaveLength(1);
  });

  it("refetches the token after resetCsrfToken", async () => {
    const t = setup([() => json(201, { name: "a" }), () => json(201, { name: "b" })]);

    await unwrap(t.client.POST("/api/v1/things", { body: { name: "a" } }));
    t.resetCsrfToken();
    await unwrap(t.client.POST("/api/v1/things", { body: { name: "b" } }));

    expect(t.csrfRequests()).toHaveLength(2);
    expect(t.thingRequests()[1]?.headers.get("X-XSRF-TOKEN")).toBe("token-2");
  });

  it("turns an error body into a typed ApiError", async () => {
    const t = setup([() => error(400, "VALIDATION_ERROR", { name: "must not be blank" })]);

    const failure = await unwrap(t.client.GET("/api/v1/things")).catch((e: unknown) => e);

    expect(failure).toBeInstanceOf(ApiError);
    expect(failure).toMatchObject({
      status: 400,
      code: "VALIDATION_ERROR",
      message: "VALIDATION_ERROR message",
      details: { name: "must not be blank" },
    });
  });

  it("maps a non-JSON error to INTERNAL_ERROR", async () => {
    const t = setup([() => new Response("Bad gateway", { status: 502 })]);

    await expect(unwrap(t.client.GET("/api/v1/things"))).rejects.toMatchObject({
      status: 502,
      code: "INTERNAL_ERROR",
      details: null,
    });
  });
});
