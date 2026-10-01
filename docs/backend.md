# FixBox — Backend

Read this when: writing or reviewing Kotlin code in `backend/`.

## 1. Stack

Kotlin · Spring Boot (latest stable, pinned in `build.gradle.kts`) · **Java 21** toolchain · Gradle Kotlin DSL (wrapper committed)
Spring Web · Spring Security · Spring Session JDBC · Spring Data JPA / Hibernate · MySQL 8.4 · Flyway · Bean Validation
springdoc-openapi · Spring Mail · AWS SDK v2 S3 (for R2 / SeaweedFS) · Bucket4j (in-memory rate limiting) · Actuator
Tests: JUnit 5 · MockK (+ springmockk) · Testcontainers (MySQL, SeaweedFS) · Spring MockMvc

Do not add other dependencies without recording why in `docs/decisions.md`. Explicitly not used: Redis, Kafka/queues, Quartz, JWT, MapStruct, Lombok.

## 2. Package layout (flat per feature)

```
backend/src/main/kotlin/com/fixbox/
├── FixboxApplication.kt
├── config/          # SecurityConfig, CorsConfig, OpenApiConfig, StorageConfig, ClockConfig
├── common/          # error/ (ErrorCode, ApiException, GlobalExceptionHandler), web/ (PageResponse), security/ (CurrentUser helper)
├── auth/            # AuthController, AuthService, AuthTokenEntity, AuthTokenRepository, RateLimiter, AuthDtos.kt
├── user/            # UserEntity, UserRepository, UserController, UserService, UserDtos.kt
├── email/           # EmailService (interface), SmtpEmailService, templates
├── storage/         # ObjectStorage (interface), S3ObjectStorage, ImageService
├── project/         # ProjectEntity, ProjectMemberEntity, ProjectController, ProjectService, ProjectAccess, ProjectDtos.kt, ProjectMapper.kt
├── invitation/
├── member/          # MemberController, MemberService, MemberDtos.kt (here, not in project/, because it calls task/)
├── task/            # TaskEntity, TaskItemEntity, TaskParticipantEntity, TaskController, TaskItemController, TaskService, TaskWorkflow.kt, TaskDtos.kt
├── calendar/
├── expense/
└── dev/             # DevDataSeeder (@Profile("local"))
```
One file per class for entities, controllers and services; DTOs of a feature live together in `XxxDtos.kt`; mapping in `XxxMapper.kt` (plain extension functions).
Request DTO fields that the API requires are **non-null** Kotlin types (so they are `required` in the spec): a missing field is `MALFORMED_REQUEST`, a present but invalid one is `VALIDATION_ERROR` with `details`.

## 3. Layer rules

- **Controller**: HTTP mapping, `@Valid` DTOs, get current user id, call one service method, return DTO. No business logic, no repositories.
- **Service**: business rules, authorization via `ProjectAccess`, `@Transactional` boundaries. Throws `ApiException(ErrorCode.X)`.
- **Repository**: Spring Data interfaces; custom JPQL / projections only where needed for performance.
- **Entities never leave the service layer.** Controllers return DTOs.
- Status transitions live in one place: `TaskWorkflow.kt` (pure functions, easy to unit test). Services call it; nothing else changes `status`.
- Use an injected `java.time.Clock` (never `Instant.now()` directly) so tests control time.

## 4. Authorization pattern

```kotlin
// ProjectAccess.kt
fun requireMember(projectId: UUID, userId: UUID): ProjectMemberEntity   // 404 PROJECT_NOT_FOUND if not a member
fun requireOwner(projectId: UUID, userId: UUID): ProjectMemberEntity    // + 403 PROJECT_OWNER_REQUIRED
```
Every service method touching a project-owned resource first resolves the resource's `projectId` (task → project, item → task → project, expense → project) and calls one of these. Never trust ids or roles from the request body.

## 5. Security configuration

- Session: Spring Session JDBC, cookie `FIXBOX_SESSION`, HttpOnly, SameSite=Lax, Secure when `fixbox.cookie-secure=true` (prod). Timeout 30 days. Session id changes on login.
  The cookie is configured in `SessionConfig` (a `DefaultCookieSerializerCustomizer`), not `server.servlet.session.cookie.*`: Boot only applies those with an embedded server, so MockMvc tests would not see them.
- Login is a normal `@PostMapping` in `AuthController` that authenticates with `AuthenticationManager` and saves the `SecurityContext` via `HttpSessionSecurityContextRepository` (no form login, no HTTP basic).
  It then applies the `SessionAuthenticationStrategy` bean (new session id + new CSRF token). The password is checked before `EMAIL_NOT_VERIFIED`, so that code only reaches someone who knows the password.
- The session principal is the **user id** as a string (`authentication.userId()` in `common/security/CurrentUser.kt`); Spring Session indexes `PRINCIPAL_NAME` by it.
- CSRF: `HttpSessionCsrfTokenRepository` + `CsrfTokenRequestAttributeHandler` (plain token), header `X-XSRF-TOKEN`, exposed by `GET /api/v1/auth/csrf`.
- 401/403 from Spring Security are written in the standard error JSON (custom `AuthenticationEntryPoint` / `AccessDeniedHandler`).
- CORS: allowed origins from `fixbox.cors.allowed-origins`, credentials allowed, never `*`.
- Invalidate other sessions after password change/reset with `FindByIndexNameSessionRepository` (`auth/SessionInvalidator`, called by the controller after the password transaction commits; the caller's own session is kept).
- Tokens (verification, reset, invitation): `SecureRandom` 32 bytes, base64url; store SHA-256 only; never log them.
- Rate limits (Bucket4j, in memory, per IP and per email where relevant): login 10/min, register 5/h, forgot/resend 5/h, reset-password 5/h per IP (D-34), invitation accept 20/h per IP (D-48). `auth/RateLimiter` + `RateLimit` enum; the IP is `request.remoteAddr` (behind a proxy in prod this needs forwarded-header handling, see FIX-082/083).
- Never log passwords, tokens, session ids, or storage credentials.

## 6. Configuration

`application.yml` (shared) + `application-local.yml` + `application-prod.yml` + `application-test.yml`. Default profile for `bootRun` is `local`.
Every secret comes from environment variables (see root `.env.example`). Custom properties live under the `fixbox.*` prefix in one `@ConfigurationProperties` class `FixboxProperties`.

## 7. Error handling

- `enum class ErrorCode(val status: HttpStatus)` mirrors the table in `docs/api.md`.
- `class ApiException(val code: ErrorCode, message: String? = null) : RuntimeException(message)`.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) maps `ApiException`, validation errors, unreadable JSON, and unknown exceptions (logged with a request id, returned as `INTERNAL_ERROR`).
- Each request gets a `requestId` (filter + MDC), returned as response header `X-Request-Id`.

## 8. OpenAPI → frontend

springdoc generates the spec. A test `OpenApiExportTest` (tag `openapi`) calls `/v3/api-docs` and writes `frontend/src/api/openapi.json`.
Command: `./gradlew exportOpenApi` (a `Test` task filtered to that tag). Run it after any API change, then `npm run api:generate` in `frontend/`.
`test` excludes the `openapi` tag, so normal test runs never touch the frontend. Output is key-sorted, pretty-printed and LF-only (stable diffs); only `/api/**` is documented and test-only controllers are excluded in `application-test.yml`.
`OpenApiConfig` always publishes `ErrorResponse` + `ErrorCode` (D-33). Non-null Kotlin properties become `required` thanks to the Jackson 2 Kotlin module (D-32); keep DTO nullability accurate, it drives the generated TS types.
CI fails if the committed `openapi.json` differs from a fresh export. Swagger UI is enabled only in `local`.

## 9. Testing

- **Unit** (fast, no Spring): `TaskWorkflow`, readiness, permission helpers, mappers with logic.
- **Integration** (`@SpringBootTest` + Testcontainers MySQL + SeaweedFS, shared containers via a base class `IntegrationTest`): every endpoint's happy path plus its auth (401), membership (404), owner (403) and validation (400) cases.
- Must-have cases: non-member cannot see a car; member cannot delete car/task or manage invitations; scheduling a non-ready task fails; unticking an item on a SCHEDULED task removes the schedule; expired/revoked invitations fail; completed task is immutable; password hash never appears in any response.
- `IntegrationTest` declares a relaxed `@MockkBean EmailService` for every subclass (one shared context); verify sends and capture raw tokens with MockK.
- Mutations in tests go through `support/Browser` (session cookie + real CSRF token from `/auth/csrf`), never `csrf()` from spring-security-test (D-35).
- Commands: `./gradlew test` (all), `./gradlew test --tests "*TaskWorkflow*"` (focused).

## 10. Definition of done (backend)

Code follows this file · migration added if schema changed · endpoint matches `docs/api.md` · authorization checked · tests added and `./gradlew test` passes · OpenAPI exported if the API changed · `DevDataSeeder` extended if a new entity needs demo data.
