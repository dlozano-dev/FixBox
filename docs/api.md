# FixBox — API Contract

Read this when: adding/changing an endpoint or calling one from the frontend.
Rules and permissions behind each endpoint are in `docs/domain.md`. The **generated OpenAPI file**
(`frontend/src/api/openapi.json`) is the machine-readable version of this document; if they disagree, fix one of them in the same change.

## 1. Conventions

- Base path **`/api/v1`**. JSON everywhere. Resource bodies are returned directly (no `data` wrapper).
- IDs are UUID strings. Instants are ISO-8601 UTC (`2026-10-04T08:00:00Z`). Plain dates are `YYYY-MM-DD`.
- Money: JSON numbers with 2 decimals, EUR.
- Updates use **PUT with the full editable object** (no PATCH, so "absent vs null" never matters). Small toggles have their own endpoint.
- Mutations on a task or its items return the full `TaskDetail`, so the client can replace its cache in one step.
- Pagination: `?page=0&size=20` (max 100) → `{ "items": [], "page": 0, "size": 20, "totalItems": 0, "totalPages": 0 }`.
- Auth: session cookie `FIXBOX_SESSION` (HttpOnly, SameSite=Lax, Secure in production). Every endpoint requires a session except those marked 🌐.
- CSRF: every non-GET request sends header `X-XSRF-TOKEN` with the token from `GET /auth/csrf`. Refetch the token after login/logout, and once on a `CSRF_INVALID` error.
- Health: `GET /actuator/health` 🌐 (outside `/api/v1`).

## 2. Errors

```json
{ "code": "VALIDATION_ERROR", "message": "Request validation failed",
  "details": { "title": "must not be blank" }, "path": "/api/v1/projects/…/tasks", "timestamp": "2026-10-01T10:00:00Z" }
```
The frontend decides behavior by `code`, never by `message`. `details` is only filled for `VALIDATION_ERROR`.

| Code | HTTP | When |
|---|---|---|
| VALIDATION_ERROR | 400 | Bean validation failed |
| MALFORMED_REQUEST | 400 | Unreadable JSON, bad enum, bad UUID, missing parameter, unsupported method or content type |
| INVALID_TOKEN | 400 | Verification/reset token unknown, used or expired |
| CURRENT_PASSWORD_INVALID | 400 | Change password with wrong current password |
| AUTHENTICATION_REQUIRED | 401 | No/expired session |
| INVALID_CREDENTIALS | 401 | Wrong email or password |
| EMAIL_NOT_VERIFIED | 403 | Login before verification |
| CSRF_INVALID | 403 | Missing/wrong CSRF token |
| PROJECT_OWNER_REQUIRED | 403 | Member tried an owner-only action |
| TASK_PARTICIPANT_REQUIRED | 403 | Start/stop/complete by a non-participant |
| NOT_FOUND | 404 | Unknown route (authenticated caller) |
| PROJECT_NOT_FOUND | 404 | Missing project **or caller is not a member** |
| TASK_NOT_FOUND / TASK_ITEM_NOT_FOUND / EXPENSE_NOT_FOUND / MEMBER_NOT_FOUND / INVITATION_NOT_FOUND | 404 | |
| USERNAME_TAKEN / EMAIL_TAKEN | 409 | Registration conflict |
| INVITATION_EXPIRED / INVITATION_REVOKED | 422 | |
| OWNER_CANNOT_LEAVE | 422 | Owner leaving the car or a task |
| TASK_COMPLETED | 422 | Any change to a completed task |
| TASK_NOT_READY | 422 | Scheduling a task that is not READY |
| TASK_INVALID_TRANSITION | 422 | Any other illegal status change |
| IMAGE_UPLOAD_INVALID | 422 | Uploaded object missing, too big, wrong type or wrong key |
| RATE_LIMITED | 429 | Too many auth attempts |
| INTERNAL_ERROR | 500 | Unexpected; no stack trace in body |

Adding a code = add it to this table and to the backend `ErrorCode` enum in the same change.

## 3. Shared shapes

```ts
ImageUrls   = { url: string; thumbUrl: string }            // presigned GET, signed for 1 h, reused while ≥ 30 min remain (D-53)
UserRef     = { id: string; username: string; avatarThumbUrl: string | null }
CurrentUser = { id; username; email; language: "EN"|"ES"; emailVerified: boolean; avatar: ImageUrls | null }
UploadTarget = { storageKey; uploadUrl; thumbStorageKey; thumbUploadUrl; expiresAt }   // presigned PUT, valid 10 min
ImageConfirm = { storageKey; thumbStorageKey; width: number; height: number }   // width/height of the full image, 1..3840 (UHD, D-56)
```

## 4. Auth

| Method & path | Body | Response |
|---|---|---|
| GET `/auth/csrf` 🌐 | – | `{ token }` |
| POST `/auth/register` 🌐 | `{ username, email, password, language? }` | 201 (no body), sends verification email |
| POST `/auth/verify-email` 🌐 | `{ token }` | 204 |
| POST `/auth/resend-verification` 🌐 | `{ email }` | 204 always |
| POST `/auth/login` 🌐 | `{ email, password }` | 200 `CurrentUser` + session cookie (session id rotated) |
| POST `/auth/logout` | – | 204 |
| GET `/auth/me` | – | 200 `CurrentUser` or 401 |
| POST `/auth/forgot-password` 🌐 | `{ email }` | 204 always |
| POST `/auth/reset-password` 🌐 | `{ token, newPassword }` | 204, other sessions invalidated |
| POST `/auth/change-password` | `{ currentPassword, newPassword }` | 204, other sessions invalidated |

Rate limited (per IP + per email): login, register, resend-verification, forgot-password, invitation accept; reset-password per IP only (no email in the request).

## 5. Current user

| Method & path | Body | Response |
|---|---|---|
| PUT `/users/me/settings` | `{ language }` | `CurrentUser` |
| POST `/users/me/avatar/upload-url` | – | `UploadTarget` |
| PUT `/users/me/avatar` | `ImageConfirm` | `CurrentUser` |
| DELETE `/users/me/avatar` | – | 204 |

Avatar upload follows the same flow and checks as car images (§6 Images), with keys under `users/{userId}/avatar/`. DELETE is idempotent.

## 6. Projects (cars)

```ts
ProjectInput = { brand; model; version?; year; powerHp?; displacementCc?; fuelType; chassis?; bodyType?;
                 mileageKm?; colorHex?; initialCost?; notes? }
ProjectSummary = { id; brand; model; version; year; colorHex; myRole: "OWNER"|"MEMBER";
                   mainImage: ImageUrls | null; openTaskCount: number }
ProjectDetail = ProjectInput & { id; myRole; owner: UserRef;
                   images: { MAIN?: ImageUrls; EXTERIOR?: ImageUrls; INTERIOR?: ImageUrls; ENGINE?: ImageUrls };
                   memberCount: number;
                   taskCounts: { TODO: number; READY: number; SCHEDULED: number; IN_PROGRESS: number; COMPLETED: number };
                   costSummary: { initialCost: number; partsTotal: number; expensesTotal: number; totalInvested: number };
                   createdAt; updatedAt }
```

| Method & path | Who | Body | Response |
|---|---|---|---|
| GET `/projects` | any | – | `ProjectSummary[]` (all cars I own or joined, newest first) |
| POST `/projects` | any | `ProjectInput` | 201 `ProjectDetail` |
| GET `/projects/{projectId}` | member | – | `ProjectDetail` |
| PUT `/projects/{projectId}` | owner | `ProjectInput` | `ProjectDetail` |
| DELETE `/projects/{projectId}` | owner | – | 204 |

Validation: brand/model required ≤ 60, version/chassis ≤ 60, bodyType ≤ 40, notes ≤ 5000, year 1900..next year, numbers ≥ 0, colorHex `#RRGGBB` (returned uppercase), initialCost ≥ 0 with ≤ 2 decimals. Strings are trimmed; blank optional strings become null (D-38).
`images` only contains uploaded slots. `openTaskCount` counts tasks that are not COMPLETED.

### Images
| Method & path | Who | Body | Response |
|---|---|---|---|
| POST `/projects/{projectId}/images/{slot}/upload-url` | owner | – | `UploadTarget` |
| PUT `/projects/{projectId}/images/{slot}` | owner | `ImageConfirm` | `ImageUrls` |
| DELETE `/projects/{projectId}/images/{slot}` | owner | – | 204 |

Upload flow: get `UploadTarget` → browser PUTs both WebP files to the presigned URLs → confirm with PUT.
The backend checks that the keys were issued for this project/slot (`projects/{projectId}/{slot}/{uuid}.webp` + the same `{uuid}_thumb.webp`), the objects exist, are `image/webp`, full ≤ 10 MB, thumb ≤ 1 MB; otherwise `IMAGE_UPLOAD_INVALID`.
Confirming replaces the slot's image and deletes the old objects after commit; confirming the slot's current keys again is a no-op. DELETE is idempotent (204 for an empty slot). Unknown slot → `MALFORMED_REQUEST`.

## 7. Members and invitations

| Method & path | Who | Body | Response |
|---|---|---|---|
| GET `/projects/{projectId}/members` | member | – | `{ user: UserRef; role; joinedAt }[]` (owner first) |
| DELETE `/projects/{projectId}/members/{userId}` | owner | – | 204 (target must be MEMBER) |
| POST `/projects/{projectId}/leave` | member | – | 204 (`OWNER_CANNOT_LEAVE` for owner) |
| GET `/projects/{projectId}/invitations` | owner | – | `{ id; createdAt; expiresAt }[]` active only |
| POST `/projects/{projectId}/invitations` | owner | – | 201 `{ id; url; expiresAt }` (url shown only now) |
| DELETE `/projects/{projectId}/invitations/{invitationId}` | owner | – | 204 (revoke) |
| GET `/invitations/{token}` 🌐 | anyone | – | `{ project: { brand; model; year; mainImageThumbUrl }; owner: { username }; expiresAt; alreadyMember: boolean \| null }` |
| POST `/invitations/{token}/accept` | any | – | `{ projectId }` (idempotent) |

Preview and accept: unknown token → `INVITATION_NOT_FOUND`, revoked → `INVITATION_REVOKED` (before expired), expired → `INVITATION_EXPIRED`; accept is rate limited (20/h per IP). Revoke is idempotent; an id from another car → `INVITATION_NOT_FOUND` (D-48).
Members: list order is owner first, then `joinedAt`, then username; a target that is not a member of the car → `MEMBER_NOT_FOUND` (remove is not idempotent); removing the owner → `OWNER_CANNOT_LEAVE`; leave/remove also delete that user's task participations in the car (D-49).
Generated TS: `ProjectMember`, `InvitationSummary`, `CreatedInvitation`, `InvitationPreview` (`InvitationProject`, `InvitationOwner`), `AcceptedInvitation`.

## 8. Tasks

```ts
TaskInput   = { category; title; description?; priority?; estimatedDurationMinutes? }
TaskSummary = { id; projectId; category; title; priority; status; sortOrder;
                itemCount; availableItemCount; participants: UserRef[];
                scheduledStartAt: string | null; scheduledDurationMinutes: number | null }
TaskItem    = { id; type: "PART"|"TOOL"; name; quantity; unitPrice; url; notes; available; sortOrder }
TaskDetail  = TaskSummary & { description; estimatedDurationMinutes; items: TaskItem[];
                estimatedPartsCost: number;
                project: { id; brand; model; colorHex; myRole };
                allowedActions: ("EDIT"|"DELETE"|"SCHEDULE"|"UNSCHEDULE"|"START"|"STOP"|"COMPLETE"|"JOIN"|"LEAVE")[];
                createdBy: UserRef; createdAt; updatedAt }
```
`allowedActions` is computed by the backend for the current user; the UI shows buttons from it and never re-derives the rules.
Validation: title required ≤ 200 (trimmed), description ≤ 5000 (blank → null), `estimatedDurationMinutes` 1..10080, `priority` defaults to MEDIUM. Completed tasks reject `PUT` with `TASK_COMPLETED`.
Routes addressed by `/tasks/{taskId}` answer `TASK_NOT_FOUND` to non-members, like for a missing task (D-39). `TaskDetail.project` is the `TaskProject` schema in OpenAPI; `Page<T>` is `PageResponse<T>`.

| Method & path | Who | Body | Response |
|---|---|---|---|
| GET `/projects/{projectId}/tasks?category=&status=&page=&size=` | member | – | `Page<TaskSummary>`; default excludes COMPLETED; `status` accepts a comma list (or repeated `status=`); ordered by `category` (EXTERIOR, INTERIOR, ENGINE), then `sortOrder` (by `updatedAt desc` when only COMPLETED); default size 50, max 100 |
| POST `/projects/{projectId}/tasks` | member | `TaskInput` | 201 `TaskDetail` |
| PUT `/projects/{projectId}/tasks/order` | member | `{ category; taskIds: string[] }` (every open, i.e. not COMPLETED, task of that category exactly once, else `VALIDATION_ERROR` on `taskIds`) | 204 |
| GET `/tasks/{taskId}` | member | – | `TaskDetail` |
| PUT `/tasks/{taskId}` | member | `TaskInput` (changing category appends to the end) | `TaskDetail` |
| DELETE `/tasks/{taskId}` | owner | – | 204 |

### Items
| Method & path | Who | Body | Response |
|---|---|---|---|
| POST `/tasks/{taskId}/items` | member | `{ type; name; quantity?; unitPrice?; url?; notes?; available? }` | 201 `TaskDetail` |
| PUT `/task-items/{itemId}` | member | same as POST | `TaskDetail` |
| PUT `/task-items/{itemId}/available` | member | `{ available: boolean }` | `TaskDetail` |
| DELETE `/task-items/{itemId}` | member | – | `TaskDetail` |

Body = `TaskItemInput`. Validation (D-40): name required ≤ 200 (trimmed); `quantity` > 0 with ≤ 2 decimals (missing → 1); `unitPrice` ≥ 0 with ≤ 2 decimals; `url` http/https only, ≤ 2048; `notes` ≤ 5000; blank optional strings → null. `PUT` is the full object: missing `available` → false, missing `unitPrice`/`url`/`notes` → null. New items go to the end of their type; changing `type` appends to the end of the new type. Every item change recalculates the task status (domain.md §9) and bumps the task's `updatedAt`. Items of a COMPLETED task → `TASK_COMPLETED`. `/task-items/{itemId}` routes answer `TASK_ITEM_NOT_FOUND` to non-members. `{ available }` is required on the toggle (missing → `MALFORMED_REQUEST`).

### Workflow and participants
| Method & path | Who | Body | Response |
|---|---|---|---|
| POST `/tasks/{taskId}/schedule` | member | `{ startAt; durationMinutes }` (READY → SCHEDULED, or reschedule) | `TaskDetail` |
| DELETE `/tasks/{taskId}/schedule` | member | – (SCHEDULED → READY) | `TaskDetail` |
| POST `/tasks/{taskId}/start` | participant | – | `TaskDetail` |
| POST `/tasks/{taskId}/stop` | participant | – | `TaskDetail` |
| POST `/tasks/{taskId}/complete` | participant | – | `TaskDetail` |
| POST `/tasks/{taskId}/participants/me` | member | – | `TaskDetail` |
| DELETE `/tasks/{taskId}/participants/me` | member | – | `TaskDetail` |

Workflow (D-44): `POST /schedule` body is `ScheduleTaskRequest { startAt; durationMinutes }`, both required (missing or unreadable → `MALFORMED_REQUEST`), `durationMinutes` 15..1440 (`VALIDATION_ERROR`), past dates allowed. Schedule only from READY or SCHEDULED (reschedule replaces it); TODO → `TASK_NOT_READY`; unschedule only from SCHEDULED; start from READY/SCHEDULED; stop/complete from IN_PROGRESS; anything else → `TASK_INVALID_TRANSITION`. Checks run in this order: member (`TASK_NOT_FOUND`), completed (`TASK_COMPLETED`), participant for start/stop/complete (`TASK_PARTICIPANT_REQUIRED`), then the transition. Every transition bumps the task's `updatedAt`.

Join/leave (D-41): both idempotent (joining again or leaving a task you are not in is a success); the owner leaving → `OWNER_CANNOT_LEAVE`; a COMPLETED task → `TASK_COMPLETED`; neither bumps the task's `updatedAt`. Non-members get `TASK_NOT_FOUND`.

## 9. Calendar

```ts
CalendarEvent = { taskId; title; status; category; startAt; durationMinutes;
                  project: { id; brand; model; colorHex } }
```
| Method & path | Who | Response |
|---|---|---|
| GET `/calendar?from=&to=` | any | `CalendarEvent[]` for all my cars |
| GET `/projects/{projectId}/calendar?from=&to=` | member | `CalendarEvent[]` for one car |

`from` and `to` are instants, `from < to`, range ≤ 62 days, else `VALIDATION_ERROR`. Returns tasks with a schedule whose start is in `[from, to)`.

Details (D-45): events are ordered by `startAt`, then task id; `project.colorHex` may be `null`. A missing or unparsable `from`/`to` → `MALFORMED_REQUEST`; a bad range → `VALIDATION_ERROR` with the message under `details.to`. The per-car endpoint checks membership first (`PROJECT_NOT_FOUND`), then the range. Only the start counts: a task that started before `from` is not returned even if it is still running.

## 10. Expenses

```ts
ExpenseInput = { description; amount; expenseDate; notes?; taskId? }
Expense      = ExpenseInput & { id; task: { id; title } | null; createdBy: UserRef; createdAt }
```
| Method & path | Who | Response |
|---|---|---|
| GET `/projects/{projectId}/expenses?page=&size=` | member | `Page<Expense>` ordered by `expenseDate desc, createdAt desc` |
| POST `/projects/{projectId}/expenses` | owner | 201 `Expense` |
| PUT `/expenses/{expenseId}` | owner | `Expense` |
| DELETE `/expenses/{expenseId}` | owner | 204 |

Validation: description required ≤ 200, amount ≥ 0 with ≤ 2 decimals (≤ 10 integer digits), expenseDate `YYYY-MM-DD`, notes ≤ 5000. Strings are trimmed; blank notes become null. Default page size 20.
`taskId` must be a task of the same car, else `VALIDATION_ERROR` on `taskId`; when the task is deleted the expense stays with `taskId`/`task` null. A member writing gets `PROJECT_OWNER_REQUIRED`; a non-member gets `PROJECT_NOT_FOUND` on `/projects/{id}/expenses` and `EXPENSE_NOT_FOUND` on `/expenses/{id}` (D-58).
