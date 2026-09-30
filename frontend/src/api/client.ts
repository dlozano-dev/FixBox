import createClient from "openapi-fetch";
import type { components, paths } from "./schema";

export type ErrorCode = components["schemas"]["ErrorCode"];
type ErrorResponse = components["schemas"]["ErrorResponse"];

/** An error response from the API. Behavior is decided by `code`, never by `message` (docs/api.md §2). */
export class ApiError extends Error {
  readonly code: ErrorCode;
  readonly details: Record<string, string> | null;
  readonly status: number;

  constructor(
    status: number,
    code: ErrorCode,
    message: string,
    details: Record<string, string> | null = null,
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.details = details;
  }

  /** Builds an ApiError from a parsed error body; anything that is not the standard shape becomes INTERNAL_ERROR. */
  static from(status: number, body: unknown): ApiError {
    if (isErrorResponse(body)) {
      return new ApiError(status, body.code, body.message, body.details ?? null);
    }
    return new ApiError(status, "INTERNAL_ERROR", `Unexpected response (HTTP ${status})`);
  }
}

function isErrorResponse(body: unknown): body is ErrorResponse {
  return (
    typeof body === "object" &&
    body !== null &&
    typeof (body as ErrorResponse).code === "string" &&
    typeof (body as ErrorResponse).message === "string"
  );
}

async function readJson(response: Response): Promise<unknown> {
  try {
    return await response.clone().json();
  } catch {
    return null;
  }
}

const CSRF_HEADER = "X-XSRF-TOKEN";
const CSRF_PATH = "/api/v1/auth/csrf";
const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

interface ApiClientOptions {
  /** Empty in local dev: same-origin through the Vite proxy. */
  baseUrl?: string;
  fetch?: (request: Request) => Promise<Response>;
}

// eslint-disable-next-line @typescript-eslint/no-empty-object-type -- same constraint as openapi-fetch
export function createApiClient<P extends {} = paths>({
  baseUrl = import.meta.env.VITE_API_URL ?? "",
  fetch: baseFetch = (request) => globalThis.fetch(request),
}: ApiClientOptions = {}) {
  let csrfToken: Promise<string> | null = null;

  function loadCsrfToken(): Promise<string> {
    csrfToken ??= (async () => {
      const response = await baseFetch(
        new Request(baseUrl + CSRF_PATH, { credentials: "include" }),
      );
      if (!response.ok) throw ApiError.from(response.status, await readJson(response));
      // TODO(FIX-011): use the generated type once GET /auth/csrf is in the spec.
      const body = (await response.json()) as { token: string };
      return body.token;
    })().catch((error: unknown) => {
      csrfToken = null;
      throw error;
    });
    return csrfToken;
  }

  /** Adds the CSRF header to mutations and retries once with a fresh token on CSRF_INVALID (docs/api.md §1). */
  async function csrfFetch(request: Request): Promise<Response> {
    if (SAFE_METHODS.has(request.method)) return baseFetch(request);

    const retry = request.clone();
    request.headers.set(CSRF_HEADER, await loadCsrfToken());
    const response = await baseFetch(request);
    if (
      response.status !== 403 ||
      ApiError.from(403, await readJson(response)).code !== "CSRF_INVALID"
    ) {
      return response;
    }
    csrfToken = null;
    retry.headers.set(CSRF_HEADER, await loadCsrfToken());
    return baseFetch(retry);
  }

  return {
    client: createClient<P>({ baseUrl, credentials: "include", fetch: csrfFetch }),
    /** Call after login and logout: the session, and with it the CSRF token, changes. */
    resetCsrfToken: () => {
      csrfToken = null;
    },
  };
}

const defaultClient = createApiClient();

/** Typed API client. Only feature hooks use it, always through `unwrap`. */
export const api = defaultClient.client;
export const resetCsrfToken = defaultClient.resetCsrfToken;

/** Returns the response data or throws an ApiError, so TanStack Query sees failures as errors. */
export async function unwrap<T>(
  request: Promise<{ data?: T; error?: unknown; response: Response }>,
): Promise<T> {
  const { data, error, response } = await request;
  if (error !== undefined || !response.ok) throw ApiError.from(response.status, error);
  return data as T;
}
