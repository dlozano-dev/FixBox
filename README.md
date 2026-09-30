# FixBox

Mobile-first web app to manage car projects with friends: tasks per category, parts and tools checklists, scheduling, calendar, shared cars, expenses.

Kotlin + Spring Boot · React + TypeScript + Vite · MySQL 8.4 · Cloudflare R2. Built with Claude Code; see `CLAUDE.md`.

## 1. One-time setup (Windows)

Install, in this order:

| Tool | How | Check |
|---|---|---|
| Git for Windows | https://git-scm.com/downloads/win (also gives Claude Code its Git Bash) | `git --version` |
| JDK 21 | IntelliJ → *File → Project Structure → SDKs → + → Download JDK* → version 21, Eclipse Temurin | `java -version` |
| Node.js LTS | https://nodejs.org (LTS installer) | `node -v`, `npm -v` |
| Docker Desktop | https://www.docker.com/products/docker-desktop (accept WSL 2 when asked, then reboot) | `docker compose version` |
| Claude Code | PowerShell: `irm https://claude.ai/install.ps1 \| iex` (needs a Pro or Max plan) | `claude --version` |
| Claude Code plugin for IntelliJ | *Settings → Plugins → Marketplace → "Claude Code"* | optional, shows diffs in the IDE |

Then:
```powershell
# create an empty PRIVATE repo "fixbox" on GitHub first, then:
git clone https://github.com/<you>/fixbox.git
# copy the contents of this starter pack into the cloned folder
cd fixbox
copy .env.example .env
docker compose up -d
docker compose ps          # mysql should be "healthy"
git add . ; git commit -m "FIX-001: starter docs and local infra" ; git push
```
Open the `fixbox` folder in IntelliJ.

## 2. Daily workflow

```powershell
docker compose up -d                       # start MySQL, Mailpit, MinIO
cd backend;  .\gradlew.bat bootRun         # API  → http://localhost:8080 (after FIX-002)
cd frontend; npm run dev                   # App  → http://localhost:5173 (after FIX-003)
```
- Emails (verification, password reset): http://localhost:8025
- Image storage console: http://localhost:9001 (user `fixbox`, password from `.env`)
- Demo login once seeded: `demo@fixbox.local` / `Password123`
- Wipe local data: `docker compose down -v`

## 3. Working with Claude Code

Open a terminal in the repo folder and run `claude`. Then:

- **`/next`** — continue with the next roadmap task (custom command in `.claude/commands/next.md`).
- One task per session. When a task is done, start fresh with `/clear` before the next one: this keeps context small and saves usage.
- Review what it did (`git diff`), run the app, then push yourself (pushing is blocked for Claude in `.claude/settings.json`).
- If something in the docs is wrong or a decision changes, update the doc and add a line to `docs/decisions.md` in the same commit.

First session suggestion:
```
/next
```
(it will pick FIX-002 once you mark FIX-001 done in ROADMAP.md and PROJECT_STATUS.md.)

## 4. Troubleshooting

- `docker compose up` fails pulling `minio/minio:<tag>`: replace the tag in `docker-compose.yml` with another S3-compatible image, or comment out the `minio` service until Phase 7 (images).
- Port 3306 already used: a local MySQL is running; stop it or set `DB_PORT=3307` in `.env`.
- `gradlew.bat` "JAVA_HOME not set": point `JAVA_HOME` to the JDK 21 folder IntelliJ downloaded (usually `C:\Users\<you>\.jdks\temurin-21...`).

## 5. Docs map

`CLAUDE.md` (rules for Claude) · `ROADMAP.md` (tasks) · `PROJECT_STATUS.md` (where we are) · `docs/` (product, domain, database, api, backend, frontend, infrastructure, decisions).
