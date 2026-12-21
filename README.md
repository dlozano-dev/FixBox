# FixBox

**Plan and track work on project cars with your friends.** A mobile-first web app where each car has tasks, every task lists the parts and tools it needs, and a task becomes *ready* (and can be scheduled on a shared calendar) once everything is in the garage.

🔗 **Live:** [app.fixbox.sarl](https://app.fixbox.sarl)

![Kotlin](https://img.shields.io/badge/Kotlin-Spring_Boot_4-7F52FF?logo=kotlin&logoColor=white)
![React](https://img.shields.io/badge/React-TypeScript-3178C6?logo=react&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
![CI](https://github.com/dlozano-dev/FixBox/actions/workflows/ci.yml/badge.svg)

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="30%" alt="Dashboard with the user's cars" />
  <img src="docs/screenshots/car.png" width="30%" alt="Car overview with vehicle data and costs" />
  <img src="docs/screenshots/dark.png" width="30%" alt="Car tasks by category, dark mode" />
</p>
<p align="center">
  <img src="docs/screenshots/task.png" width="30%" alt="Scheduled task with workflow actions" />
  <img src="docs/screenshots/parts.png" width="30%" alt="Task parts checklist" />
  <img src="docs/screenshots/calendar.png" width="30%" alt="Month calendar with a scheduled task" />
</p>

## Features

- **Cars as projects** — vehicle data, four image slots with an in-browser cropper, and a running total of money invested.
- **Tasks by area** — Exterior / Interior / Engine, with priority, estimated time and manual ordering.
- **Parts & tools checklists** — quantity, price, link and notes per item; ticking the last one marks the task **READY**.
- **Task workflow** — schedule → start → complete, enforced by a server-side state machine. Unticking a part un-schedules the task automatically.
- **Calendar** — month and week views, across all your cars or per car.
- **Collaboration** — invite friends with a link, join/leave tasks, owner vs. member permissions. Friends' changes show up within ~15 s.
- **Expenses** — per-car costs on top of parts of completed tasks.
- **Accounts** — email verification, password reset, avatar, **English / Spanish**, light / dark / system theme.

## Tech stack

| Layer | Technologies |
|---|---|
| Backend | Kotlin · Spring Boot 4 · Java 21 · Spring Security (session auth + CSRF) · Spring Data JPA · Flyway · springdoc OpenAPI |
| Frontend | React · TypeScript (strict) · Vite · TanStack Query · React Router · Tailwind CSS · shadcn/ui · React Hook Form + Zod · react-i18next |
| Data | MySQL 8.4 · S3-compatible object storage (SeaweedFS locally, Cloudflare R2 in prod) |
| Testing | JUnit 5 · MockK · Testcontainers · Vitest · React Testing Library · Playwright |
| Infra | Docker Compose · GitHub Actions · Fly.io (API) · Cloudflare Pages (SPA) · Brevo (email) |

## Architecture

```
  Browser (React SPA)                         Cloudflare Pages
        │  REST + session cookie + CSRF
        ▼
  Spring Boot API ───────────► MySQL                Fly.io
        │
        ├── presigned PUT/GET ──► Cloudflare R2 (images, uploaded directly from the browser)
        └── SMTP ──────────────► Brevo (verification / reset emails)
```

The backend is organised **by feature** (`auth`, `project`, `task`, `calendar`, `invitation`, `expense`, …), each with controller → service → repository layers. Controllers only return DTOs; JPA entities never leave the service layer.

## Engineering highlights

- **The backend enforces every rule.** Each response carries `allowedActions`, so the UI only shows what the server will accept and never re-implements permission logic.
- **Typed end to end.** The OpenAPI spec is exported from the Spring app and turned into TypeScript types; CI fails if either is out of date, so frontend and backend can't drift apart.
- **Explicit state machine.** All task status changes live in one pure-Kotlin module (`TaskWorkflow`) that is unit-tested on its own.
- **Security basics done properly.** HttpOnly/SameSite session cookies, CSRF tokens, BCrypt, one-time tokens stored only as SHA-256 hashes, sessions invalidated after a password change, rate limiting on auth endpoints, private image bucket with short-lived presigned URLs.
- **Real tests.** Integration tests run against real MySQL and S3 containers (Testcontainers) and cover the 400/401/403/404 paths of every endpoint, not just the happy path. A Playwright E2E test covers the main user journey.
- **Cheap, zero-downtime production.** Blue-green deploys on Fly.io, a Class Data Sharing archive for faster JVM startup on a 512 MB machine, and a total running cost of a few euros a month.
- **Documented decisions.** Every non-obvious choice has a dated entry in [`docs/decisions.md`](docs/decisions.md) (65+ ADR-style records).

## Run it locally

Requires JDK 21, Node.js LTS and Docker.

```bash
cp .env.example .env
docker compose up -d                     # MySQL, Mailpit, SeaweedFS
cd backend && ./gradlew bootRun          # API on :8080, seeds demo data
cd frontend && npm install && npm run dev  # app on :5173
```

Log in with `demo@fixbox.local` / `Password123`. Full setup, tests and conventions: **[DEVELOPMENT.md](DEVELOPMENT.md)**.

## Documentation

The `docs/` folder is the project's specification: [product](docs/product.md) · [domain rules](docs/domain.md) · [database](docs/database.md) · [API](docs/api.md) · [backend](docs/backend.md) · [frontend](docs/frontend.md) · [infrastructure](docs/infrastructure.md) · [decisions](docs/decisions.md).

Work was planned as small, numbered tasks ([`ROADMAP.md`](ROADMAP.md)) and built with AI-assisted development using [Claude Code](https://claude.com/claude-code), with the specs in `docs/` as the source of truth.

## Author

**David Lozano** — [GitHub](https://github.com/dlozano-dev)
