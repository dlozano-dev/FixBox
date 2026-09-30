# FixBox Project Status

Current phase: 1 — Foundation
Current task: FIX-003 — Frontend scaffold.
Status: TODO
Last completed: FIX-002 — Backend scaffold (2026-09-30)
Next: FIX-003 — Frontend scaffold

## Notes for the next session
- Docs were consolidated on 2026-09-30 from 13 planning documents; see `docs/decisions.md`.
- Backend: Spring Boot 4.1.1 / Kotlin 2.3.21 / Gradle 9.8 (D-29). Jackson 3 lives in `tools.jackson.*`; Boot 4 test annotations moved (e.g. `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`).
- `./gradlew test` (8 tests) passes; `bootRun` starts against Docker MySQL and `/actuator/health` is UP.
- **FIX-012 must remove two temporary excludes** in `backend/src/main/resources/application.yml` (`spring.autoconfigure.exclude`): `JdbcSessionAutoConfiguration` (until V2 creates the session tables; sessions are in-memory until then) and `UserDetailsServiceAutoConfiguration` (default user would log a generated password).
- Integration tests extend `com.fixbox.support.IntegrationTest` (MySQL 8.4 Testcontainer via `@ServiceConnection`, MockMvc).
- `docker-compose.yml` port mapping fixed to `3307:3306` (MySQL was unreachable from the host before).
- MinIO image no longer available on Docker Hub; removed from docker-compose. Pick another local S3-compatible storage in FIX-060 and update docs/infrastructure.md. `fixbox.storage.*` properties already exist.

## If a task is left IN_PROGRESS, record here:
Completed: –
Remaining: –
Files changed: –
Tests: –
Next action: –

Last updated: 2026-09-30
