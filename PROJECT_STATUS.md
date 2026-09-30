# FixBox Project Status

Current phase: 1 — Foundation
Current task: —
Status: IDLE
Last completed: FIX-015 — Profile page `/me` (2026-09-30)
Next: FIX-020 — Projects API

## Notes for the next session
- Frontend auth (FIX-014): `features/auth/hooks.ts` (`useMe`, `useLogin`, `useLogout`, `useRegister`, `useVerifyEmail`, `useResendVerification`, `useForgotPassword`, `useResetPassword`, `setSessionUser`), `ProtectedRoute`/`GuestRoute` (D-37), `schemas.ts` (Zod, messages are i18n keys), `redirect.ts`. Shared: `components/FormField.tsx`, `components/FormAlert.tsx`, `components/ui/input.tsx` + `label.tsx`, `lib/apiErrors.ts` (`errorMessageKey`, `applyValidationErrors`; add codes to `CODES_WITH_MESSAGE` + `errors.codes.*`). `app/queryClient.ts` holds the global 401 handling. Tests: `test/renderApp.tsx` + `test/mockApi.ts`; 36 frontend tests.
- Profile (FIX-015): `PUT /api/v1/users/me/settings` lives in `user/UserController` + `UserService` (`UpdateSettingsRequest { language }`, unknown/missing language = MALFORMED_REQUEST). Frontend: `useUpdateSettings` (writes `me` cache) and `useChangePassword` in `features/auth/hooks.ts`, `changePasswordSchema`; `ProfilePage` switches the language at once and reverts on save error; `features/profile/components/ChangePasswordForm.tsx` (CURRENT_PASSWORD_INVALID on the field). User card shows initials until FIX-062 adds avatars. Test `support/Browser` now has `put(...)`. 48 backend / 42 frontend tests.
- Manual check (FIX-015, 360 px light + 500 px dark): language saved as ES and applied after reload over localStorage, wrong current password on the field, change password → success, current session kept. David's IDE backend on :8080 was an older build, so the check ran on a second bootRun (:8081, `CORS_ALLOWED_ORIGINS=http://localhost:5174`) + Vite on :5174. Test user deleted afterwards.
- Manual check (FIX-014, 360 px + desktop, dark + light): protected route → `/login?next=`, register validation + 409 on field, Mailpit verification link → verified, login → `next`, reload keeps session, logout → `/login`, forgot → Mailpit reset link → new password. Test user deleted afterwards (`users` empty again).
- Known slowness: every request that sends an email (register, resend, forgot) takes ~5 s locally, because SMTP runs synchronously after commit and the send to Mailpit is slow on this Windows machine (likely JavaMail's local hostname lookup for EHLO; try `spring.mail.properties.mail.smtp.localhost=localhost` in `application-local.yml`). Not fixed; the UI shows the button as busy meanwhile.
- Password (FIX-013): `POST /auth/forgot-password` (204 always, mails unverified users too), `/auth/reset-password` (INVALID_TOKEN; also verifies the email, ends all sessions of the user), `/auth/change-password` (CURRENT_PASSWORD_INVALID; keeps the current session, ends the others). D-34. `auth/SessionInvalidator` does the session deletion. For FIX-014/015 the generated types are `ForgotPasswordRequest`, `ResetPasswordRequest`, `ChangePasswordRequest`; the reset page reads `?token=` from the mailed `/reset-password` link.
- Tests: `support/Browser` (session cookie + real CSRF) and `support/andExpectError` are shared; never use spring-security-test `csrf()` (D-35, it caused order-dependent CSRF failures). `./gradlew test` = 45 tests.
- Sessions (FIX-012): `V2__spring_session.sql`; the temporary autoconfigure excludes are gone. Session principal = user id string → `authentication.userId()`. For FIX-013 "invalidate other sessions": `FindByIndexNameSessionRepository.findByPrincipalName(userId.toString())` and delete all except the current `session.id`. Login flow lives in `AuthController.login` + `AuthService.login`. Cookie flags are set in `config/SessionConfig.kt`.
- Rate limiting: `RateLimiter.check(RateLimit.X, clientIp, email)`; enum has LOGIN/REGISTER/RESEND_VERIFICATION/FORGOT_PASSWORD/RESET_PASSWORD — FIX-050 adds INVITATION_ACCEPT (20/h). `IntegrationTest` resets buckets before each test.
- Generated TS: nullable DTO fields come out as optional + nullable (e.g. `avatar?: ImageUrls | null`); treat `undefined` like `null` in the frontend.
- Manual check done against bootRun + Mailpit: register → 403 before verify → verify via mailed link → login (cookie HttpOnly, SameSite=Lax) → me → logout → 401. The test user was deleted afterwards, so `users` is empty for the FIX-022 seeder.
- Auth (FIX-011): `V1` creates `users` + `auth_tokens`. `UserEntity`/`UserRepository` (`findByEmail`, `existsBy…`), `AuthTokenEntity` (`isUsable(now)`), `AuthTokenType.lifetime` (24 h / 1 h), `AuthTokenRepository.invalidateOpenTokens(...)`, `common/security/SecureTokens` (`generate()`, `hash()`); reuse them for reset tokens (FIX-013) and invitations (FIX-050). `AuthService` sends emails **after commit**. `PasswordEncoder` bean (Delegating/BCrypt) is in `SecurityConfig`. UUID ↔ BINARY(16) works without annotations; `BINARY(n)` byte arrays need `@JdbcTypeCode(SqlTypes.BINARY)`.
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
- `./gradlew test` passes; `bootRun` starts against Docker MySQL and `/actuator/health` is UP.
- Integration tests extend `com.fixbox.support.IntegrationTest` (MySQL 8.4 Testcontainer via `@ServiceConnection`, MockMvc, relaxed `emailService` MockK mock). Tests clean their own tables (`deleteAll` in `@BeforeEach`/`@AfterEach`).
- `docker-compose.yml` port mapping fixed to `3307:3306` (MySQL was unreachable from the host before).
- MinIO image no longer available on Docker Hub; removed from docker-compose. Pick another local S3-compatible storage in FIX-060 and update docs/infrastructure.md. `fixbox.storage.*` properties already exist.

## If a task is left IN_PROGRESS, record here:
(nothing)

Last updated: 2026-09-30
