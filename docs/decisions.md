# FixBox — Decision Log

Read this when: something in older notes or your own assumptions contradicts the docs, or before changing an architectural choice.
Newest at the bottom. To change a decision, add a new entry that supersedes the old one; don't edit history.

The 13 original planning documents ("Car Project Manager" steps 0–12) are **superseded** by `docs/`. They are not in this repo on purpose.

| # | Date | Decision | Why |
|---|---|---|---|
| D-01 | 2026-09-30 | Product name **FixBox**; "project" in code = "car" in UI | Final name |
| D-02 | 2026-09-30 | **MySQL 8.4** (not PostgreSQL) | Later docs converged on MySQL; both are fine |
| D-03 | 2026-09-30 | API prefix **`/api/v1`** | Cheap now, protects the future iOS client |
| D-04 | 2026-09-30 | **Server-side sessions** (Spring Session JDBC), HttpOnly cookie, no JWT/refresh tokens | Simplest secure option for web; token auth for mobile can be added later behind the same user model |
| D-05 | 2026-09-30 | **BCrypt** via `DelegatingPasswordEncoder` | Built into Spring Security, can migrate algorithm later |
| D-06 | 2026-09-30 | One **`task_items`** table with type PART/TOOL; **no personal tool inventory** in v1 | Same shape and behavior; inventory added complexity for little value |
| D-07 | 2026-09-30 | READY is **computed** by the backend; no "mark ready" endpoint | Single source of truth for readiness |
| D-08 | 2026-09-30 | **Any task participant** can start, stop and complete; owner is always a participant | Matches the product requirement that members complete tasks; step-2 owner-only rule dropped |
| D-09 | 2026-09-30 | Schedule = `startAt + durationMinutes`, stored on the task row | No separate table needed for 0..1 schedule |
| D-10 | 2026-09-30 | v1 includes expenses, category images, dark mode. **Comments, maintenance, public profiles, PWA, notifications, `.ics`** are backlog | Fit the timeline; category images and dark mode requested by David |
| D-11 | 2026-09-30 | No Zustand/Redux; TanStack Query + local state | No global client state needed |
| D-12 | 2026-09-30 | Frontend types **generated from OpenAPI** (openapi-typescript + openapi-fetch) | Frontend and backend can't drift |
| D-13 | 2026-09-30 | UI kit: **Tailwind + shadcn/ui** | Owned source components, fast to build |
| D-14 | 2026-09-30 | **Flat** task routes (`/tasks/{id}`, `/task-items/{id}`, `/expenses/{id}`) | Shorter URLs; access still checked through the parent project |
| D-15 | 2026-09-30 | Flyway migrations in `backend/src/main/resources/db/migration` (no root `database/` folder) | Flyway default, one less config |
| D-16 | 2026-09-30 | Backend packages **flat per feature** | Less boilerplate for a small app |
| D-17 | 2026-09-30 | Main image **optional**, placeholder until uploaded | Upload needs the project id; avoids a two-step create |
| D-18 | 2026-09-30 | Total invested = **initial cost + expenses**; part prices are an informational task estimate | Avoids double counting |
| D-19 | 2026-09-30 | Browser crops and resizes to WebP **full + thumb**; backend only validates | Presigned direct upload means the backend never sees the bytes |
| D-20 | 2026-09-30 | Live updates by **polling every 15 s** (TanStack Query) | Zero infrastructure; enough for 3 users |
| D-21 | 2026-09-30 | Email in v1 (verification + reset). Local: **Mailpit**; prod: free SMTP tier | Required by auth flows |
| D-22 | 2026-09-30 | **Hard delete** with DB cascades; no soft delete in v1 | Soft delete adds a filter to every query for no current need |
| D-23 | 2026-09-30 | Updates via **PUT full object**; availability toggle has its own endpoint | Avoids PATCH null/absent ambiguity in Kotlin |
| D-24 | 2026-09-30 | Images private, served with **presigned GET URLs**; local storage = **MinIO** | Same S3 code for local and R2; nothing public by accident |
| D-25 | 2026-09-30 | CSRF token via `GET /auth/csrf` + `X-XSRF-TOKEN` header | Works across `app.` / `api.` subdomains |
| D-26 | 2026-09-30 | Single currency **EUR**, no currency columns | Multi-currency is out of scope |
| D-27 | 2026-09-30 | Invitation links reusable until expiry (7 days) or revoke | From the domain model |
| D-28 | 2026-09-30 | Generic error code **`NOT_FOUND`** (404) for unknown routes; unsupported method/content type map to `MALFORMED_REQUEST` | The error table had no code for an authenticated request to a route that doesn't exist; decided with David in FIX-002 |
| D-29 | 2026-09-30 | Backend on **Spring Boot 4.1** (Jackson 3, Testcontainers 2, springdoc 3, springmockk 5), Kotlin version = the one managed by the Boot BOM, Gradle 9.8 | "Latest stable" at scaffold time; matching versions avoid compatibility surprises |
| D-30 | 2026-09-30 | Frontend on **Vite 8, React 19, React Router 8, Tailwind 4, Vitest 5, ESLint 10**; Node **≥ 22.22** (LTS 24 locally). **TypeScript pinned to 5.9** | Latest stable at scaffold time; TS 6/7 not yet supported by typescript-eslint and openapi-typescript (FIX-004) |
| D-31 | 2026-09-30 | shadcn/ui support deps: `clsx`, `tailwind-merge`, `class-variance-authority`, `radix-ui`, `tw-animate-css`; `prettier-plugin-tailwindcss` for class order | What shadcn components require; part of D-13 |
| D-32 | 2026-09-30 | Backend `runtimeOnly` **`com.fasterxml.jackson.module:jackson-module-kotlin`** (Jackson 2, BOM-managed) next to the Jackson 3 one | springdoc/swagger-core still resolves schemas with Jackson 2; without this module non-null Kotlin properties are not `required` and every generated TS field becomes optional. Found in FIX-004 |
| D-33 | 2026-09-30 | `ErrorResponse` and `ErrorCode` (`enumAsRef`) are always published in the OpenAPI spec (`OpenApiConfig`); `api/client.ts` exposes `unwrap()` that throws `ApiError`, and maps non-standard error bodies to `INTERNAL_ERROR` | Typed errors in the frontend before any endpoint references them; one way for hooks to turn failures into TanStack Query errors. FIX-004 |
| D-34 | 2026-09-30 | Reset-password rate limit **5/h per IP** (no email in the request). Forgot-password also mails unverified users, and a successful reset sets `email_verified = true` | The mailed link proves inbox ownership; avoids a dead end for users who lost the verification mail. Decided with David in FIX-013 |
| D-35 | 2026-09-30 | Integration tests send **real CSRF tokens** (`support/Browser`), never spring-security-test's `csrf()` | `csrf()` replaces the shared `CsrfFilter`'s repository with one using the default `X-CSRF-TOKEN` header, breaking later real-token tests in the same context (order-dependent failures). FIX-013 |
| D-36 | 2026-09-30 | Frontend form deps: **`react-hook-form`, `zod` (v4), `@hookform/resolvers`** | Already the form stack in frontend.md §1/§5; installed in FIX-014 for the auth forms |
| D-37 | 2026-09-30 | Auth guards: `ProtectedRoute` wraps every app screen, `GuestRoute` wraps login/register/forgot-password; verify-email, reset-password and invite work with or without a session. Logout does a full page load to `/login` | A logged-in user never sees login forms; a fresh page after logout drops all in-memory state. FIX-014 |
| D-38 | 2026-10-01 | Car input: `notes` max **5000** chars (column is TEXT); strings are trimmed and blank optional strings stored as null; `colorHex` stored uppercase; `openTaskCount` = tasks not COMPLETED; car list sorted by car `createdAt` desc | The docs gave no notes limit and no normalization rules; decided in FIX-020 (small, reversible API details) |
| D-39 | 2026-10-01 | Tasks API details: `PUT /tasks/order` takes exactly the **open** (not COMPLETED) tasks of the category, else `VALIDATION_ERROR` on `taskIds`; completed tasks keep their `sortOrder`. Task `description` max **5000**, title trimmed, blank description → null, `estimatedDurationMinutes` 1..**10080**. Task list `size` default 50, max 100 (`VALIDATION_ERROR` outside 1..100). List order by category in enum order (EXTERIOR, INTERIOR, ENGINE), then `sortOrder`. Non-members get **`TASK_NOT_FOUND`** on `/tasks/{taskId}` routes (same as a missing task) | The default list hides completed tasks, so the client cannot send them; the rest were gaps in the docs. Decided with David in FIX-030 |
| D-40 | 2026-10-01 | Task item details: name ≤ 200 trimmed; `notes` ≤ **5000**; blank optional strings → null; `quantity` > 0, 2 decimals, default 1; `unitPrice` ≥ 0, 2 decimals; `url` http/https only, ≤ 2048. `PUT /task-items/{id}` is a full object (missing `available` → false). `sortOrder` is per task + type (new and re-typed items go last; no item reorder endpoint in v1). Any item change bumps the task's `updatedAt`. Non-members get **`TASK_ITEM_NOT_FOUND`** on `/task-items/{itemId}` routes (like D-39) | Gaps in the docs; decided in FIX-031 following D-38/D-39 (small, reversible API details) |
| D-41 | 2026-10-01 | Participants: `POST`/`DELETE /tasks/{id}/participants/me` are **idempotent** (already in / not in → success with `TaskDetail`), don't bump the task's `updatedAt`, and reject COMPLETED tasks (`TASK_COMPLETED`) before checking `OWNER_CANNOT_LEAVE`. Member leave/removal (FIX-051) calls `TaskParticipantService.removeFromProject`, which deletes the user's participations in **every** task of the car, completed ones included (domain.md §6 wins over completed immutability) | Gaps in the docs; decided in FIX-032 following the idempotent invitation accept (small, reversible API details) |
| D-42 | 2026-10-01 | Task list UI: status filter chips in `?status=` (All open = API default, or one status incl. Completed); reorder with **up/down buttons** (no drag-and-drop library), only in the "All open" view because the API needs every open task of the category; reorder and create are not optimistic (frontend.md §3 limits optimistic updates to item toggle and join/leave). A category loads in one page of 100 tasks (API max) | No new dependency for drag; follows D-39. Decided in FIX-033 (small, reversible UI details) |
