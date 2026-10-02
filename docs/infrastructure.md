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

**Testing on a phone (same Wi-Fi).** Run `npm run dev -- --host` and open `http://<PC-LAN-IP>:5173`. The Vite proxy drops the browser's `Origin`, so the backend's CORS list doesn't matter in local dev (D-57). Start the backend with the LAN address for storage and links, otherwise image uploads and images fail on the phone (presigned URLs point at the phone's own `localhost`) and email/invite links open `localhost`:
```bash
APP_BASE_URL=http://<PC-LAN-IP>:5173 \
STORAGE_ENDPOINT=http://<PC-LAN-IP>:9000 \
./gradlew bootRun
```
(IntelliJ: same two in the run configuration's environment variables.) Windows Firewall must allow inbound 5173 and 9000 on the private network.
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
- R2 needs a CORS policy (bucket → Settings → CORS Policy), otherwise the browser's presigned PUT fails its preflight (`CORS not configured for this bucket`). Public access stays **disabled**.
  ```json
  [{ "AllowedOrigins": ["https://app.fixbox.sarl"], "AllowedMethods": ["GET", "PUT"], "AllowedHeaders": ["Content-Type"], "MaxAgeSeconds": 3600 }]
  ```
- Old objects are deleted after a replacement is confirmed or a car is deleted (after DB commit; failures are only logged).

## 4. Email

- `EmailService` interface → `SmtpEmailService` (Spring Mail). Emails: verification (link `{app-base-url}/verify-email?token=`), password reset (`/reset-password?token=`). Templates in EN and ES, plain HTML, no external assets: `backend/src/main/resources/email/<name>-<en|es>.html` with `{{username}}` / `{{link}}` placeholders (HTML-escaped, no template engine); subjects in `EmailTemplate`.
- Send failures are logged (without the link/token) and swallowed, so the auth endpoints answer the same whether or not the mail went out.
- Local: Mailpit. Production: **Brevo** SMTP relay `smtp-relay.brevo.com:587`, free tier 300 emails/day (D-61), SMTP auth + mandatory STARTTLS and 10 s timeouts (`application-prod.yml`); sender `no-reply@fixbox.sarl`, domain verified with SPF/DKIM in Cloudflare DNS.

## 5. CI (GitHub Actions)

`.github/workflows/ci.yml` on every push and PR:
- backend: JDK 21, `./gradlew test` (Testcontainers works on `ubuntu-latest`), OpenAPI export + `git diff --exit-code frontend/src/api/openapi.json`.
- frontend: Node LTS, `npm ci`, `npm run api:generate` + diff check, lint, typecheck, test, build.

`.github/workflows/deploy.yml` deploys the API to Fly.io (§6). The frontend is deployed by Cloudflare Pages itself.

## 6. Production (decided in FIX-081, implemented in FIX-082)

Target shape:
```
app.<domain>  → static frontend on a CDN (e.g. Cloudflare Pages)
api.<domain>  → backend Docker image on managed hosting, always-on (no cold starts), ≥ 512 MB RAM
MySQL 8.4     → managed, not publicly reachable, automatic backups
R2            → images
Cloudflare    → DNS + TLS
```
Chosen in FIX-081 (D-61, prices checked 2026-10-01); API host changed to Fly.io in FIX-082 (D-62):
| Piece | Service | Cost |
|---|---|---|
| API | **Fly.io** app `fixbox`, Amsterdam, shared-cpu-1x 512 MB, 1 machine always on (`auto_stop_machines = 'off'`, `min_machines_running = 1`), bluegreen deploys, health check `/actuator/health`, `backend/Dockerfile`, config `backend/fly.toml` (D-63) | ≈ $3–4/month |
| MySQL | **Aiven for MySQL free plan** (managed, automatic backups, 1 GB disk, 76 connections), assigned region Amsterdam; TLS required (`sslMode=REQUIRED` in `application-prod.yml`) | free |
| Frontend | Cloudflare Pages | free |
| Images | Cloudflare R2 | free tier |
| Email | Brevo SMTP (§4) | free tier |
| Domain | `fixbox.sarl`, DNS on Cloudflare | ≈ 5 €/year |

Aiven free-plan caveats: no SLA, no choice of cloud/region (Aiven may move it), may be powered off after inactivity (notice first, power back on in the console). Assigned region checked in FIX-082: Amsterdam (EU), so the free plan stays. FIX-083 adds a nightly `mysqldump` to R2 so a lost free DB costs at most a day of data, and the uptime check catches a power-off.

Image: `backend/Dockerfile` (multi-stage, Gradle `bootJar` → `eclipse-temurin:21-jre`, non-root user `fixbox`, `SPRING_PROFILES_ACTIVE=prod`, heap `MaxRAMPercentage=60`, Serial GC, C1-only JIT, a Class Data Sharing archive `app.jsa` written by a no-DB training run at build time (D-63), port 8080). Checked locally: Flyway on an empty DB, `/actuator/health` UP, Swagger/api-docs 404, `Secure` session cookie, ~400 MB in a 512 MB container.

Live setup (FIX-082):
- `https://app.fixbox.sarl` → Cloudflare **Pages** project (Git integration, not Workers): root `frontend`, `npm run build`, output `dist`, env `VITE_API_URL=https://api.fixbox.sarl` (baked in at build time; change → redeploy). Pages rebuilds on every push to `master`; with no `404.html` it serves `index.html` for client routes.
- `https://api.fixbox.sarl` → `CNAME fixbox.fly.dev` (Cloudflare **DNS only**, grey cloud) + `fly certs add api.fixbox.sarl`. The app also answers on `https://fixbox.fly.dev`; it needs public IPs (`fly ips allocate-v4 --shared`, `fly ips allocate-v6`) or the hostname has no address.
- Backend env vars (§2) are Fly secrets: `fly secrets set NAME=value -a fixbox`. Prod values: `MAIL_HOST=smtp-relay.brevo.com`, `MAIL_PORT=587` (`application-prod.yml` turns on SMTP auth + mandatory STARTTLS), `MAIL_FROM=no-reply@fixbox.sarl`, `APP_BASE_URL` and `CORS_ALLOWED_ORIGINS` = `https://app.fixbox.sarl`, `COOKIE_SECURE=true`, `STORAGE_REGION=auto`, `STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com`.
- Deploy: `.github/workflows/deploy.yml` on push to `master` touching `backend/**` (or manually): backend tests, then `flyctl deploy --remote-only` from `backend/` with repo secret `FLY_API_TOKEN` (`fly tokens create deploy -a fixbox`). Machine size is the `[[vm]]` block in `fly.toml`, applied by the next deploy. `strategy = 'bluegreen'`: the new machine starts next to the old one and takes traffic once healthy (`wait_timeout = '10m'`; startup is ~2–3 min on the shared CPU), so deploys have no downtime and Flyway migrations must stay compatible with the previous release while both run. Anything that restarts the machine outside a deploy (`fly secrets set` without `--stage`, `fly machine restart`, host maintenance) means minutes of downtime, during which Fly's proxy answers without CORS headers and the browser reports a CORS error: set secrets with `fly secrets set --stage …` and then deploy.
- App and API are same-site (`fixbox.sarl`), so the `SameSite=Lax` session cookie is sent on the API's cross-origin `fetch` with credentials.

Selection criteria: no cold starts, Docker support, env-var secrets, automatic deploy from GitHub, MySQL 8 available, total target < 10 €/month. Verify current pricing and free tiers when choosing; write the choice in `docs/decisions.md`.
Rules: Flyway runs on startup and a failed migration stops the app; secrets only in the host's env settings; `COOKIE_SECURE=true`; CORS only for `https://app.<domain>`; Swagger UI disabled; health check on `/actuator/health`.
