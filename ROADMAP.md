# FixBox Roadmap

States: `[ ]` TODO · `[~]` IN_PROGRESS · `[!]` BLOCKED · `[x]` DONE. IDs are never reused.
Each task lists the docs to read (`→`) and what "done" means. Work top to bottom unless a dependency says otherwise.

## Phase 0 — Setup

- [X] **FIX-001 — Repo and tools ready.** Private GitHub repo `fixbox` created, this starter pack committed, tools from README installed, `docker compose up -d` works.

## Phase 1 — Foundation

- [x] **FIX-002 — Backend scaffold.** → backend.md, infrastructure.md
  Gradle Kotlin DSL + wrapper, Spring Boot latest stable, Java 21 toolchain, all dependencies from backend.md §1, profiles `local/test/prod`, `FixboxProperties`, Actuator health only, Flyway (no migrations yet), `ErrorCode` / `ApiException` / `GlobalExceptionHandler`, request-id filter, CORS, Security config skeleton (everything under `/api/v1` authenticated except 🌐 routes), `IntegrationTest` base with Testcontainers.
  Done: `.\gradlew.bat bootRun` starts against Docker MySQL; `GET /actuator/health` is UP; a test asserts the error JSON shape for an unknown route.
- [x] **FIX-003 — Frontend scaffold.** → frontend.md, product.md §5–6
  Vite React TS strict, Tailwind + shadcn init, design tokens light/dark + theme switcher logic, React Router with placeholder pages for every route, AppLayout (bottom nav mobile / sidebar desktop), TanStack Query provider, react-i18next with en/es + parity test, ESLint + Prettier, Vitest, Vite proxy to 8080.
  Done: `npm run dev` shows the layout in both themes and languages; lint, typecheck, test and build pass.
- [x] **FIX-004 — OpenAPI pipeline.** → backend.md §8, frontend.md §3
  `OpenApiExportTest` + `exportOpenApi` Gradle task, `npm run api:generate`, `api/client.ts` (CSRF, credentials, ApiError), `queryKeys.ts`.
  Done: exported spec committed, generated `schema.d.ts` compiles, client unit-tested with a mocked fetch.
- [x] **FIX-005 — CI.** → infrastructure.md §5. Done: workflow green on `master`.

## Phase 2 — Auth

- [x] **FIX-010 — Email service.** → infrastructure.md §4. `EmailService`, SMTP impl, EN/ES templates for verification and reset. Done: test with a mocked `JavaMailSender` renders both languages with the right link; manual check that a mail arrives in Mailpit.
- [x] **FIX-011 — Register + verify email.** → domain.md §3, api.md §4, database.md (V1). Endpoints register, verify-email, resend-verification, csrf. Done: tests for validation, duplicates (409), token expiry/reuse, "always 204" behavior.
- [x] **FIX-012 — Login, logout, session, me.** → backend.md §5, database.md (V2). Spring Session JDBC, rate limiting. Done: tests for wrong password, unverified, session rotation, logout, 401 JSON, CSRF required on POST.
- [x] **FIX-013 — Password reset + change password.** Done: tests incl. other sessions invalidated.
- [x] **FIX-014 — Frontend auth.** Login, register, verify-email, forgot/reset pages, auth bootstrap (`useMe`), ProtectedRoute with `?next=`, 401 handling. Done: full flow works manually against Mailpit; component tests for forms.
- [x] **FIX-015 — Profile page `/me`.** Language (saved via `PUT /users/me/settings`), theme, change password, logout. Avatar comes in FIX-062.

## Phase 3 — Cars

- [x] **FIX-020 — Projects API.** → domain.md §4 §13, api.md §6, database.md (V3). CRUD + owner membership + `ProjectAccess` + `ProjectDetail` counts (task counts may return zeros until tasks exist; cost summary = initial cost until expenses exist). Done: permission tests (non-member 404, member 403).
- [x] **FIX-021 — Frontend cars.** Dashboard car cards, create/edit form (color picker, validation), delete with confirmation, car overview skeleton with placeholder hero and category tabs.
- [x] **FIX-022 — Dev seed data v1.** → database.md §5. Users + both demo cars + membership. Later tasks extend the seeder.

## Phase 4 — Tasks

- [x] **FIX-030 — Tasks API.** → domain.md §7 §9 §11, api.md §8, database.md (V4). Task CRUD, list with filters/pagination, reorder, `TaskDetail` with `allowedActions`, owner/creator participants on create.
- [x] **FIX-031 — Items + readiness.** `TaskWorkflow.kt` with unit tests for every transition in domain.md §9; item endpoints; recalculation in the same transaction.
- [x] **FIX-032 — Participants.** Join/leave, owner cannot leave, removal on member leave (hook ready for FIX-051).
- [x] **FIX-033 — Frontend task list.** Category tabs, task cards, status filter incl. Completed, drag or up/down reorder, create task sheet.
- [x] **FIX-034 — Frontend task detail.** Inline autosave, items checklist (optimistic), add/edit/delete item sheet, "Missing: …" reason, estimated parts cost, participants join/leave, action buttons from `allowedActions`.

## Phase 5 — Scheduling and calendar

- [x] **FIX-040 — Workflow endpoints.** schedule/reschedule/unschedule/start/stop/complete + completed immutability. Tests for every rule.
- [x] **FIX-041 — Calendar endpoints.** Global + per car, range validation.
- [x] **FIX-042 — Frontend scheduling.** Schedule bottom sheet (date, time, duration), workflow buttons, status badges.
- [x] **FIX-043 — Frontend calendar + dashboard upcoming.** Month and week views (own components with date-fns), car colors, tap → task. Dashboard "Upcoming" (next 14 days).

## Phase 6 — Collaboration

- [x] **FIX-050 — Invitations API.** → domain.md §6, api.md §7, database.md (V5). Create, list, revoke, public preview, accept (idempotent, rate limited).
- [x] **FIX-051 — Members API.** List, remove member, leave car (+ participation cleanup).
- [x] **FIX-052 — Frontend collaboration.** Members page, create link + share (Web Share API, copy fallback), revoke, `/invite/:token` page incl. logged-out → login/register → back → accept.
- [x] **FIX-053 — Live updates.** Polling config from frontend.md §3; verify two browsers see each other's ticks within ~15 s.

## Phase 7 — Images

- [x] **FIX-060 — Storage service.** → infrastructure.md §3, database.md (V6). `ObjectStorage` on SeaweedFS (D-52, MinIO images gone), presign PUT/GET, head, delete; tests against a SeaweedFS Testcontainer.
- [x] **FIX-061 — Image endpoints.** Project slots + avatar, validation, replacement cleanup, URLs in all DTOs, deletion on car delete.
- [x] **FIX-062 — Frontend images.** Cropper, WebP full/thumb, upload progress, car hero, category tab images, avatar on `/me` and everywhere `UserRef` is shown.

## Phase 8 — Expenses

- [x] **FIX-070 — Expenses API.** → domain.md §12, api.md §10, database.md (V7). CRUD (owner), list (member), cost summary in `ProjectDetail`.
- [x] **FIX-071 — Frontend expenses.** Expenses page, add/edit sheet (optional link to a task), cost summary card on the car overview.

## Phase 9 — Ship it

- [x] **FIX-080 — Quality pass.** Seeder covers all features, Playwright happy path (register → verify → create car → task → items → schedule → complete; invite → accept), Lighthouse mobile ≥ 90 on dashboard and car overview, accessibility check.
- [x] **FIX-081 — Hosting decision.** → infrastructure.md §6. Compare current options, write decision in `docs/decisions.md`, backend `Dockerfile`. Needs David's approval (money).
- [~] **FIX-082 — Deploy.** Domain, Cloudflare DNS, managed MySQL, R2 bucket + CORS, SMTP, secrets, deploy workflow on push to `master`.
- [ ] **FIX-083 — Production hardening.** Cookie/CORS/CSRF checks on the live site, security headers, backups verified, uptime check on `/actuator/health`.

## Backlog (v2 — not scheduled)

Task comments · maintenance history · public profiles · PWA · notifications · `.ics` export · personal tool inventory · native iOS app (React Native + Expo).
