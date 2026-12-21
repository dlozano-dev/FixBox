# FixBox — Developer guide

How to run, test and work on FixBox locally. For what the app is, see [README.md](README.md).

## 1. One-time setup (Windows)

Install, in this order:

| Tool | How | Check |
|---|---|---|
| Git for Windows | https://git-scm.com/downloads/win (also gives Claude Code its Git Bash) | `git --version` |
| JDK 21 | IntelliJ → *File → Project Structure → SDKs → + → Download JDK* → version 21, Eclipse Temurin | `java -version` |
| Node.js LTS | https://nodejs.org (LTS installer) | `node -v`, `npm -v` |
| Docker Desktop | https://www.docker.com/products/docker-desktop (accept WSL 2 when asked, then reboot) | `docker compose version` |
| Claude Code (optional) | PowerShell: `irm https://claude.ai/install.ps1 \| iex` | `claude --version` |

Then:
```powershell
git clone https://github.com/dlozano-dev/FixBox.git
cd FixBox
copy .env.example .env
docker compose up -d
docker compose ps          # mysql should be "healthy"
cd frontend; npm install
```

## 2. Daily workflow

```powershell
docker compose up -d                       # start MySQL, Mailpit, SeaweedFS
cd backend;  .\gradlew.bat bootRun         # API  → http://localhost:8080 (profile local, seeds demo data)
cd frontend; npm run dev                   # App  → http://localhost:5173
```
- Demo login: `demo@fixbox.local` / `Password123`
- Emails (verification, password reset): http://localhost:8025 (Mailpit)
- Image storage console: http://localhost:9001 (user `fixbox`, password from `.env`)
- Swagger UI (local profile only): http://localhost:8080/swagger-ui.html
- Wipe local data: `docker compose down -v`
- Testing on a phone on the same Wi-Fi: see `docs/infrastructure.md` §1.

## 3. Tests and checks

```bash
cd backend && ./gradlew test                      # unit + integration (Testcontainers, needs Docker)
cd backend && ./gradlew test --tests "*Name*"     # focused test
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
cd frontend && npm run e2e                        # Playwright happy path (starts bootRun + Vite)
```
CI (`.github/workflows/ci.yml`) runs the same checks on every push and fails if the OpenAPI spec or the generated TS types are stale.

## 4. Changing the API

The backend is the source of truth for API types:
```bash
cd backend && ./gradlew exportOpenApi             # writes frontend/src/api/openapi.json
cd frontend && npm run api:generate               # regenerates src/api/schema.d.ts
```
Never hand-write or edit the generated types. Update `docs/api.md` in the same commit.

## 5. Conventions

- Work is tracked in `ROADMAP.md` as `FIX-0xx` tasks; commits are `FIX-0xx: short description`.
- Decisions that change or fill gaps in the spec go to `docs/decisions.md` (`D-xx`) in the same commit.
- Never edit an applied Flyway migration; add a new one.
- All UI text goes through i18n (EN + ES). Check mobile (360 px) and dark mode.
- No new dependency without a line in `docs/decisions.md`.

## 6. Working with Claude Code

The repo is set up for AI-assisted development with [Claude Code](https://claude.com/claude-code): `CLAUDE.md` holds the rules, `docs/` is the spec.

- **`/next`** — continue with the next roadmap task (custom command in `.claude/commands/next.md`).
- One task per session; `/clear` before the next one to keep context small.
- Review the diff, run the app, then push yourself (pushing is blocked for Claude in `.claude/settings.json`).

## 7. Deployment

- API: Fly.io, deployed by `.github/workflows/deploy.yml` on push to `master` touching `backend/**` (tests first, then blue-green deploy).
- Frontend: Cloudflare Pages, rebuilt on every push to `master`.
- Images: Cloudflare R2 (private bucket, presigned URLs). Email: Brevo SMTP.

Details, env vars and secrets: `docs/infrastructure.md`.

## 8. Troubleshooting

- `docker compose up` fails pulling `chrislusf/seaweedfs:<tag>`: pick another published tag in `docker-compose.yml` (and `IntegrationTest`), or any S3-compatible image (D-52).
- Port 3306 already used: a local MySQL is running; stop it or set `DB_PORT=3307` in `.env`.
- `gradlew.bat` "JAVA_HOME not set": point `JAVA_HOME` to the JDK 21 folder IntelliJ downloaded (usually `C:\Users\<you>\.jdks\temurin-21...`).

## 9. Docs map

| Need | File |
|---|---|
| Screens, scope, UX | `docs/product.md` |
| Business rules, statuses, permissions | `docs/domain.md` |
| Tables, migrations, seed data | `docs/database.md` |
| Endpoints, DTOs, error codes | `docs/api.md` |
| Kotlin structure, security, tests | `docs/backend.md` |
| React structure, API layer, design system | `docs/frontend.md` |
| Docker, env vars, storage, email, CI, deploy | `docs/infrastructure.md` |
| Why something is the way it is | `docs/decisions.md` |
| Task history | `ROADMAP.md` |
