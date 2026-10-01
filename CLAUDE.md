# FixBox

Mobile-first web app to manage work on cars with friends. A **project = one car** (code says project, UI says car).
Cars have tasks in 3 fixed categories (EXTERIOR / INTERIOR / ENGINE); tasks list PART/TOOL items; when every item is available the task is READY and can be scheduled on the app calendar. Friends join via invitation links.

## Stack
- `backend/` Kotlin · Spring Boot · Java 21 · Gradle KTS · Spring Security (sessions) · JPA · MySQL 8.4 · Flyway
- `frontend/` React · TypeScript · Vite · TanStack Query · Tailwind + shadcn/ui · react-i18next (EN/ES)
- Local infra via `docker-compose.yml`: MySQL, Mailpit (email), SeaweedFS (S3 images). Prod images: Cloudflare R2.

## Where to look (read only what the task needs)
| Need | File |
|---|---|
| What to build next | `PROJECT_STATUS.md`, then `ROADMAP.md` |
| Screens, scope, UX, v1 vs backlog | `docs/product.md` |
| Business rules, statuses, permissions | `docs/domain.md` |
| Tables, migrations, seed data | `docs/database.md` |
| Endpoints, DTO shapes, error codes | `docs/api.md` |
| Kotlin structure, security, tests | `docs/backend.md` |
| React structure, API layer, design system | `docs/frontend.md` |
| Docker, env vars, storage, email, CI, deploy | `docs/infrastructure.md` |
| Why something is the way it is | `docs/decisions.md` |

## Session workflow
1. Read `PROJECT_STATUS.md` and the current task in `ROADMAP.md`.
2. Resume the IN_PROGRESS task, else take the first unblocked TODO. **One task per session.**
3. Read only the docs the task points to (→) and the code you will touch. Do not scan the whole repo.
4. Implement → test → update docs if behavior changed.
5. Mark the task `[x]` in `ROADMAP.md`, update `PROJECT_STATUS.md`, commit as `FIX-0xx: short description`.
6. If you can't finish (context, error, missing decision): leave it `[~]`, fill the IN_PROGRESS block in `PROJECT_STATUS.md` (done / remaining / files / tests / next action), and stop.

## Hard rules
- The docs are the spec. **Don't invent** endpoints, columns, enum values, statuses, permissions or features. If something is missing or contradictory, stop and ask; if you and David decide something, add it to `docs/decisions.md`.
- Backlog items in `docs/product.md` §4 are out of scope unless the roadmap task says otherwise.
- Backend enforces every rule and permission; the frontend only reflects it (`allowedActions`).
- Never expose JPA entities from controllers; use DTOs. Never edit an applied migration; add a new one.
- Frontend uses **generated** API types only (`npm run api:generate`); never hand-write them or edit generated files.
- API change = update `docs/api.md` + re-export OpenAPI + regenerate client in the same task.
- No secrets in git or in `VITE_*` vars. Never log passwords, tokens or session ids.
- No new dependency without a line in `docs/decisions.md`.
- All UI text through i18n (EN + ES). Check mobile (360 px) and dark mode.
- Prefer existing patterns in the codebase over new ones. Keep changes small.

## Commands (bash / Git Bash — Claude Code on Windows runs Git Bash)
```bash
docker compose up -d                              # infra (David usually has it running)
cd backend && ./gradlew test                      # backend tests (needs Docker)
cd backend && ./gradlew test --tests "*Name*"     # focused test
cd backend && ./gradlew exportOpenApi             # writes frontend/src/api/openapi.json
cd backend && ./gradlew bootRun                   # API on :8080 (profile local, seeds demo data)
cd frontend && npm run api:generate               # regenerate TS types from openapi.json
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
cd frontend && npm run dev                        # app on :5173
cd frontend && npm run e2e                        # Playwright happy path (needs docker compose; starts bootRun + Vite)
```
Don't start long-running servers (`bootRun`, `npm run dev`) unless the task needs a manual check; prefer tests.
Demo login (local only): `demo@fixbox.local` / `Password123`. Emails: http://localhost:8025. SeaweedFS admin UI: http://localhost:9001.

## Done means
Task acceptance met · relevant tests pass · build passes · docs updated if behavior changed · ROADMAP + PROJECT_STATUS updated. "It compiles" is not done.
