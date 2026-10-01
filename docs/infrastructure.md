# FixBox — Infrastructure

Read this when: touching Docker, environment variables, storage, email, CI or deployment.

## 1. Local development (Windows + IntelliJ IDEA)

```
Frontend  Vite dev server   http://localhost:5173   (proxies /api and /actuator → 8080)
Backend   Spring Boot       http://localhost:8080   (profile: local)
MySQL     Docker            localhost:3307          db/user: fixbox
Mailpit   Docker            SMTP localhost:1025 · inbox UI http://localhost:8025
SeaweedFS Docker            S3 API http://localhost:9000 · admin UI http://localhost:9001 · bucket fixbox-local
```
Only the infrastructure runs in Docker; frontend and backend run natively for fast reload and debugging.

```powershell
docker compose up -d                 # MySQL + Mailpit + SeaweedFS (the backend creates the bucket on startup in the local profile)
cd backend;  .\gradlew.bat bootRun   # applies Flyway migrations, seeds demo data
cd frontend; npm install; npm run dev
```

**Testing on a phone (same Wi-Fi).** Run `npm run dev -- --host` and open `http://<PC-LAN-IP>:5173`. Start the backend with the LAN address too, otherwise login fails with a generic error (Spring answers `403 Invalid CORS request` for the unknown origin), images don't load (presigned URLs point at the phone's own `localhost`) and email/invite links open `localhost`:
```bash
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://<PC-LAN-IP>:5173 \
APP_BASE_URL=http://<PC-LAN-IP>:5173 \
STORAGE_ENDPOINT=http://<PC-LAN-IP>:9000 \
./gradlew bootRun
```
(IntelliJ: same three in the run configuration's environment variables.) Windows Firewall must allow inbound 5173 and 9000 on the private network.
Reset local data: `docker compose down -v` then `up -d` again.
Demo login: `demo@fixbox.local` / `Password123` (local profile only).
All emails sent locally (verification, reset) appear in Mailpit, nothing leaves your machine.

## 2. Environment variables

Root `.env` (git-ignored) is read by Docker Compose; the backend reads the same names (IntelliJ run configuration: enable the `.env` file via the EnvFile option, or rely on the defaults in `application-local.yml`, which match `.env.example`).

| Variable | Used by | Example (local) |
|---|---|---|
| DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD | backend, compose | localhost / 3307 (host port; container listens on 3306) / fixbox / fixbox / fixbox-local-pw |
| DB_ROOT_PASSWORD | compose | root-local-pw |
| MAIL_HOST / MAIL_PORT / MAIL_USERNAME / MAIL_PASSWORD / MAIL_FROM | backend | localhost / 1025 / – / – / FixBox <no-reply@fixbox.local> |
| STORAGE_ENDPOINT / STORAGE_REGION / STORAGE_BUCKET / STORAGE_ACCESS_KEY / STORAGE_SECRET_KEY | backend, compose | http://localhost:9000 / us-east-1 (R2: auto) / fixbox-local / fixbox / fixbox-local-secret |
| APP_BASE_URL | backend (links in emails & invitations) | http://localhost:5173 |
| CORS_ALLOWED_ORIGINS | backend | http://localhost:5173 |
| COOKIE_SECURE | backend | false (true in prod) |
| VITE_API_URL | frontend | empty locally (same origin via proxy) |

Never commit real values. Never put a secret in a `VITE_*` variable (they are shipped to the browser).

## 3. Object storage

- Interface `ObjectStorage` (presign PUT, presign GET, head, delete) implemented with the AWS SDK v2 S3 client, **path-style** access.
- Local and tests: SeaweedFS (`weed mini`, image pinned in `docker-compose.yml` and `IntegrationTest`; D-52). Any S3-compatible server works if that tag disappears. Its S3 port allows any CORS origin, so the browser can PUT/GET from :5173. With `fixbox.storage.create-bucket=true` (local and test profiles) the backend creates the bucket at startup. Production: Cloudflare R2 (S3-compatible, same code, different env vars).
- Bucket is **private**. Images are served through presigned GET URLs (1 h) returned in API responses.
- Keys: `projects/{projectId}/{slot}/{uuid}.webp`, `…/{uuid}_thumb.webp`, `users/{userId}/avatar/{uuid}.webp`, `…_thumb.webp`.
- R2 needs a CORS rule allowing `PUT` and `GET` from the production app origin.
- Old objects are deleted after a replacement is confirmed or a car is deleted (after DB commit; failures are only logged).

## 4. Email

- `EmailService` interface → `SmtpEmailService` (Spring Mail). Emails: verification (link `{app-base-url}/verify-email?token=`), password reset (`/reset-password?token=`). Templates in EN and ES, plain HTML, no external assets: `backend/src/main/resources/email/<name>-<en|es>.html` with `{{username}}` / `{{link}}` placeholders (HTML-escaped, no template engine); subjects in `EmailTemplate`.
- Send failures are logged (without the link/token) and swallowed, so the auth endpoints answer the same whether or not the mail went out.
- Local: Mailpit. Production: a free-tier transactional SMTP provider chosen in FIX-081 (compare current free limits at that time).

## 5. CI (GitHub Actions)

`.github/workflows/ci.yml` on every push and PR:
- backend: JDK 21, `./gradlew test` (Testcontainers works on `ubuntu-latest`), OpenAPI export + `git diff --exit-code frontend/src/api/openapi.json`.
- frontend: Node LTS, `npm ci`, `npm run api:generate` + diff check, lint, typecheck, test, build.

## 6. Production (decided in FIX-081, implemented in FIX-082)

Target shape:
```
app.<domain>  → static frontend on a CDN (e.g. Cloudflare Pages)
api.<domain>  → backend Docker image on managed hosting, always-on (no cold starts), ≥ 512 MB RAM
MySQL 8.4     → managed, not publicly reachable, automatic backups
R2            → images
Cloudflare    → DNS + TLS
```
Selection criteria: no cold starts, Docker support, env-var secrets, automatic deploy from GitHub, MySQL 8 available, total target < 10 €/month. Verify current pricing and free tiers when choosing; write the choice in `docs/decisions.md`.
Rules: Flyway runs on startup and a failed migration stops the app; secrets only in the host's env settings; `COOKIE_SECURE=true`; CORS only for `https://app.<domain>`; Swagger UI disabled; health check on `/actuator/health`.
