# FixBox Project Status

Current phase: 1 — Foundation
Current task: FIX-005 — CI.
Status: IN_PROGRESS (waiting for first green run on GitHub)
Last completed: FIX-004 — OpenAPI pipeline (2026-09-30)
Next: FIX-005 — CI

## Notes for the next session
- OpenAPI (FIX-004): `./gradlew exportOpenApi` (runs `OpenApiExportTest`, tag `openapi`, excluded from `test`) → `frontend/src/api/openapi.json`; then `npm run api:generate` → `schema.d.ts`. Both files are committed. Spec has no paths yet, only `ErrorResponse`/`ErrorCode`. For FIX-005 CI: export + `git diff --exit-code frontend/src/api/openapi.json`.
- `api/client.ts`: `api` (openapi-fetch), `unwrap()` → data or `ApiError { status, code, message, details }`, `resetCsrfToken()` (call after login/logout, FIX-012/014). CSRF token fetched from `/api/v1/auth/csrf` with plain fetch — **FIX-011: once that endpoint is in the spec, replace the inline `{ token: string }` type (TODO in client.ts)**. AUTHENTICATION_REQUIRED redirect is still FIX-014.
- `api/queryKeys.ts` has the keys from frontend.md §3; add new ones there.
- Kotlin DTO nullability drives generated TS optionality (D-32): non-null → `required`.
- Frontend (D-30/D-31): Vite 8, React 19, React Router 8 (`createBrowserRouter`, import from `react-router`), Tailwind 4 (CSS-first config in `src/styles/globals.css`, tokens mapped via `@theme inline` → classes like `bg-surface`, `text-text-secondary`), Vitest 5 + RTL (jsdom). **TypeScript pinned to 5.9** — openapi-typescript (FIX-004) peers on TS ^5. Node ≥ 22.22 (local: v24.19.0 LTS).
- Frontend checks: `npm run lint` (ESLint + prettier --check), `typecheck`, `test` (19 tests), `build` all pass.
- Routes live in `src/app/router.tsx` (`routes` is exported for tests via `createMemoryRouter`); every product.md §5 route has a placeholder page in its feature folder using `PlaceholderPage`. No ProtectedRoute yet (FIX-014).
- `/me` placeholder already has working theme + language switchers (FIX-015 extends it; language must then also be saved via `PUT /users/me/settings`).
- shadcn: `components.json` exists and the root `tsconfig.json` has the `@/*` path, so `npx shadcn@latest add <component>` writes to `src/components/ui/`. Generated components use shadcn's default token names (`bg-accent`, `ring-ring`, `destructive`…): adapt them to FixBox tokens, as done in `button.tsx`.
- Docs were consolidated on 2026-09-30 from 13 planning documents; see `docs/decisions.md`.
- Backend: Spring Boot 4.1.1 / Kotlin 2.3.21 / Gradle 9.8 (D-29). Jackson 3 lives in `tools.jackson.*`; Boot 4 test annotations moved (e.g. `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`).
- `./gradlew test` (8 tests) passes; `bootRun` starts against Docker MySQL and `/actuator/health` is UP.
- **FIX-012 must remove two temporary excludes** in `backend/src/main/resources/application.yml` (`spring.autoconfigure.exclude`): `JdbcSessionAutoConfiguration` (until V2 creates the session tables; sessions are in-memory until then) and `UserDetailsServiceAutoConfiguration` (default user would log a generated password).
- Integration tests extend `com.fixbox.support.IntegrationTest` (MySQL 8.4 Testcontainer via `@ServiceConnection`, MockMvc).
- `docker-compose.yml` port mapping fixed to `3307:3306` (MySQL was unreachable from the host before).
- MinIO image no longer available on Docker Hub; removed from docker-compose. Pick another local S3-compatible storage in FIX-060 and update docs/infrastructure.md. `fixbox.storage.*` properties already exist.

## If a task is left IN_PROGRESS, record here:
Completed: `.github/workflows/ci.yml` (push + PR; jobs `backend`: JDK 21 Temurin, setup-gradle, `./gradlew test`, `exportOpenApi` + diff on openapi.json; `frontend`: Node lts/*, `npm ci`, `api:generate` + diff on schema.d.ts, lint, typecheck, test, build). `backend/gradlew` marked executable in git (was 100644 → would fail on Linux runners). All steps run locally with no diff.
Remaining: push to GitHub and confirm both jobs are green (push from this session failed: GitHub auth). Default branch is `master`, not `main`; the workflow runs on every branch.
Files changed: `.github/workflows/ci.yml`, `backend/gradlew` (mode only).
Tests: backend `./gradlew test exportOpenApi` OK; frontend lint/typecheck/test (19)/build OK.
Next action: David pushes `master`; if CI is green mark FIX-005 `[x]` and move on to FIX-010. If red, fix from the Actions log.

Last updated: 2026-09-30
