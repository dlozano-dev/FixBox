# FixBox Project Status

Current phase: 1 — Foundation
Current task: —
Status: IDLE
Last completed: FIX-011 — Register + verify email (2026-09-30)
Next: FIX-012 — Login, logout, session, me

## Notes for the next session
- Auth (FIX-011): `V1` creates `users` + `auth_tokens`. `UserEntity`/`UserRepository` (`findByEmail`, `existsBy…`), `AuthTokenEntity` (`isUsable(now)`), `AuthTokenType.lifetime` (24 h / 1 h), `AuthTokenRepository.invalidateOpenTokens(...)`, `common/security/SecureTokens` (`generate()`, `hash()`); reuse them for reset tokens (FIX-013) and invitations (FIX-050). `AuthService` sends emails **after commit**. `PasswordEncoder` bean (Delegating/BCrypt) is in `SecurityConfig`. UUID ↔ BINARY(16) works without annotations; `BINARY(n)` byte arrays need `@JdbcTypeCode(SqlTypes.BINARY)`.
- **FIX-012 must add rate limiting to register and resend-verification too** (backend.md §5: register 5/h, resend 5/h); FIX-011 left it out because the roadmap puts rate limiting in FIX-012.
- `api/client.ts` now uses the generated `CsrfTokenResponse` type.
- Email (FIX-010): inject `EmailService` and call `sendVerificationEmail(to, username, language, rawToken)` / `sendPasswordResetEmail(...)`; it builds the frontend link and never throws on SMTP failure. `com.fixbox.user.Language` (EN/ES) already exists — reuse it for the `users.language` column in FIX-011. Tested in `SmtpEmailServiceTest` (mocked `JavaMailSender`); a manual send to Mailpit worked.
- OpenAPI (FIX-004): `./gradlew exportOpenApi` (runs `OpenApiExportTest`, tag `openapi`, excluded from `test`) → `frontend/src/api/openapi.json`; then `npm run api:generate` → `schema.d.ts`. Both files are committed. Spec now has the FIX-011 auth paths. CI checks both are up to date.
- `api/client.ts`: `api` (openapi-fetch), `unwrap()` → data or `ApiError { status, code, message, details }`, `resetCsrfToken()` (call after login/logout, FIX-012/014). CSRF token fetched from `/api/v1/auth/csrf` with plain fetch. AUTHENTICATION_REQUIRED redirect is still FIX-014.
- `api/queryKeys.ts` has the keys from frontend.md §3; add new ones there.
- Kotlin DTO nullability drives generated TS optionality (D-32): non-null → `required`.
- Frontend (D-30/D-31): Vite 8, React 19, React Router 8 (`createBrowserRouter`, import from `react-router`), Tailwind 4 (CSS-first config in `src/styles/globals.css`, tokens mapped via `@theme inline` → classes like `bg-surface`, `text-text-secondary`), Vitest 5 + RTL (jsdom). **TypeScript pinned to 5.9** — openapi-typescript (FIX-004) peers on TS ^5. Node ≥ 22.22 (local: v24.19.0 LTS).
- Frontend checks: `npm run lint` (ESLint + prettier --check), `typecheck`, `test` (19 tests), `build` all pass.
- Routes live in `src/app/router.tsx` (`routes` is exported for tests via `createMemoryRouter`); every product.md §5 route has a placeholder page in its feature folder using `PlaceholderPage`. No ProtectedRoute yet (FIX-014).
- `/me` placeholder already has working theme + language switchers (FIX-015 extends it; language must then also be saved via `PUT /users/me/settings`).
- shadcn: `components.json` exists and the root `tsconfig.json` has the `@/*` path, so `npx shadcn@latest add <component>` writes to `src/components/ui/`. Generated components use shadcn's default token names (`bg-accent`, `ring-ring`, `destructive`…): adapt them to FixBox tokens, as done in `button.tsx`.
- Docs were consolidated on 2026-09-30 from 13 planning documents; see `docs/decisions.md`.
- Backend: Spring Boot 4.1.1 / Kotlin 2.3.21 / Gradle 9.8 (D-29). Jackson 3 lives in `tools.jackson.*`; Boot 4 test annotations moved (e.g. `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`).
- CI (FIX-005): `.github/workflows/ci.yml` runs on every push/PR, any branch (jobs `backend`, `frontend`; see infrastructure.md §5). Green on GitHub. Default branch is `master`. `backend/gradlew` must stay executable in git.
- `./gradlew test` (25 tests) passes; `bootRun` starts against Docker MySQL and `/actuator/health` is UP.
- **FIX-012 must remove two temporary excludes** in `backend/src/main/resources/application.yml` (`spring.autoconfigure.exclude`): `JdbcSessionAutoConfiguration` (until V2 creates the session tables; sessions are in-memory until then) and `UserDetailsServiceAutoConfiguration` (default user would log a generated password).
- Integration tests extend `com.fixbox.support.IntegrationTest` (MySQL 8.4 Testcontainer via `@ServiceConnection`, MockMvc, relaxed `emailService` MockK mock). Tests clean their own tables (`deleteAll` in `@BeforeEach`/`@AfterEach`).
- `docker-compose.yml` port mapping fixed to `3307:3306` (MySQL was unreachable from the host before).
- MinIO image no longer available on Docker Hub; removed from docker-compose. Pick another local S3-compatible storage in FIX-060 and update docs/infrastructure.md. `fixbox.storage.*` properties already exist.

## If a task is left IN_PROGRESS, record here:
(nothing)

Last updated: 2026-09-30
