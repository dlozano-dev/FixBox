# FixBox — Domain Rules

Read this when: implementing or changing any business rule, status transition or permission.
This file is the single source of truth for behavior. Tables are in `docs/database.md`, endpoints in `docs/api.md`.

## 1. Entities

| Entity | Meaning |
|---|---|
| User | Account: username, email, password hash, avatar, language, email verified |
| Project | Exactly one car. Has exactly one OWNER |
| ProjectMember | A user's membership in a project, role OWNER or MEMBER. The owner also has a row |
| ProjectInvitation | Reusable invitation link for a project |
| ProjectImage | One image per slot: MAIN, EXTERIOR, INTERIOR, ENGINE |
| Task | A piece of work on a car, in one fixed category |
| TaskItem | A PART or TOOL a task needs, with an availability checkbox |
| TaskParticipant | A user participating in a task |
| Schedule | `startAt` + `durationMinutes` stored on the task itself (0 or 1 per task) |
| Expense | Money spent on a car |
| AuthToken | Email-verification and password-reset tokens |

"Project" is the code name. The UI says **car** ("My cars", "Add car").

## 2. Fixed enums (never add values without updating this file)

- `ProjectRole`: OWNER, MEMBER
- `ImageSlot`: MAIN, EXTERIOR, INTERIOR, ENGINE
- `TaskCategory`: EXTERIOR, INTERIOR, ENGINE (fixed, not editable, not extendable)
- `TaskPriority`: LOW, MEDIUM (default), HIGH
- `TaskStatus`: TODO, READY, SCHEDULED, IN_PROGRESS, COMPLETED
- `TaskItemType`: PART, TOOL
- `FuelType`: PETROL, DIESEL, HYBRID, ELECTRIC, LPG, OTHER
- `Language`: EN, ES
- `AuthTokenType`: EMAIL_VERIFICATION, PASSWORD_RESET

## 3. Users

- Register with username, email, password. Username: 3–30 chars, `[a-z0-9_]`, stored lowercase, unique. Email: unique, stored lowercase.
- Password: 10–128 chars, at least one letter and one digit. Stored with BCrypt (Spring `DelegatingPasswordEncoder`).
- Email must be verified before login succeeds (`EMAIL_NOT_VERIFIED`).
- Verification token lifetime 24 h. Reset token lifetime 1 h. Tokens are single-use, stored only as SHA-256 hashes.
- Password reset and password change invalidate all other sessions of that user (change keeps the current one).
- Forgot-password mails unverified users too; a successful reset also verifies the email (D-34). A new forgot-password request invalidates earlier reset tokens.
- Forgot-password and resend-verification always answer 204, whether or not the email exists.
- Resending the verification email invalidates the user's earlier verification tokens; already verified users get no email.
- Avatar is optional; UI falls back to initials.

## 4. Projects (cars)

Fields: brand*, model*, version, year*, powerHp, displacementCc, fuelType*, chassis, bodyType, mileageKm, colorHex, initialCost, notes. (* required)
- Display name = `brand + " " + model` (e.g. "Mercedes-Benz E280").
- year: 1900 .. current year + 1. Numbers ≥ 0. colorHex `#RRGGBB`. initialCost ≥ 0, EUR.
- Creating a project creates the OWNER membership in the same transaction.
- Main image is optional; UI shows a placeholder until one is uploaded.
- Deleting a project is a **hard delete**: DB rows cascade; image objects are deleted from storage after commit.
- No license plate, no VIN — ever.

## 5. Images

- 4 slots per project: MAIN, EXTERIOR, INTERIOR, ENGINE. At most one image per slot.
- Category tabs use the EXTERIOR / INTERIOR / ENGINE images; missing → icon placeholder.
- The browser crops and resizes, then uploads two WebP files directly to storage: `full` (longest side ≤ 3840 px, UHD) and `thumb` (longest side ≤ 1024 px); D-56.
- Replacing an image deletes the previous objects after the new one is confirmed.
- User avatars follow the same flow (one slot, square crop).

## 6. Membership and invitations

- A user has at most one membership per project. Exactly one OWNER per project.
- OWNER creates invitation links. A link is **reusable** by several people until it expires (7 days) or is revoked.
- Token: 32 random bytes, base64url, only the SHA-256 hash is stored.
- Opening a link shows the car preview (brand, model, year, main image thumb, owner username). Logged-out users log in / register and come back.
- Accepting creates a MEMBER membership. Accepting when already a member is a no-op success.
- OWNER can remove a MEMBER. A MEMBER can leave. OWNER cannot leave (no ownership transfer in v1).
- Removing / leaving also deletes that user's task participations in the project.

## 7. Tasks

Fields: title* (≤ 200), description (optional), category*, priority (default MEDIUM), estimatedDurationMinutes (optional, > 0), sortOrder, status, createdBy.

- New tasks are appended to the end of their category (`sortOrder = max + 1`).
- Reordering is per project + category; the client sends the full ordered id list.
- COMPLETED tasks are hidden from the default task list and returned only when filtered by status.
- COMPLETED tasks are **immutable**: no edits, no item changes, no participant changes. Only OWNER can delete them.
- Last write wins for concurrent edits (no conflict resolution).

## 8. Task items (parts and tools)

Fields: type* (PART/TOOL), name* (≤ 200), quantity (> 0, default 1), unitPrice (≥ 0, optional), url (optional, http/https only), notes, available (default false).
- The same thing is one item with a quantity, not repeated rows.
- Estimated parts cost of a task = Σ quantity × unitPrice of PART items. It counts in the car's total invested **only once the task is COMPLETED** (§12, D-64). TOOL prices never count.

## 9. Status machine (the most important rules)

`status` is stored for fast filtering, but TODO/READY are **derived by the backend**. No endpoint sets READY or TODO directly.

```
isReady(task) = every item.available == true      (a task with zero items is ready)

TODO  <──── recalculated automatically ────>  READY
READY        ── schedule ──>        SCHEDULED
SCHEDULED    ── unschedule ──>      READY (schedule deleted)
SCHEDULED    ── item becomes unavailable / unavailable item added ──> TODO (schedule deleted)
READY | SCHEDULED ── start ──>      IN_PROGRESS (schedule kept if it exists)
IN_PROGRESS  ── stop ──>            recalculated TODO or READY (schedule deleted)
IN_PROGRESS  ── complete ──>        COMPLETED (terminal, schedule cleared)
```

Recalculation runs, in the same transaction, after: item created, item updated (available flag), item deleted.
- In TODO / READY: status = isReady ? READY : TODO.
- In SCHEDULED: if not ready → TODO and delete the schedule.
- In IN_PROGRESS: items can still be edited; status does not change.
- In COMPLETED: item changes are rejected (`TASK_COMPLETED`).

Invalid transitions return 422 `TASK_INVALID_TRANSITION` (or `TASK_NOT_READY` when scheduling a non-ready task).

## 10. Scheduling

- Schedule = `startAt` (UTC instant) + `durationMinutes` (15 .. 1440). Default duration in the UI = task estimate or 60.
- Rescheduling updates the existing schedule. No schedule history.
- Past dates are allowed (logging work after the fact).
- Calendar shows all SCHEDULED and IN_PROGRESS tasks that have a schedule, using the car's color.

## 11. Participants

- OWNER is always a participant of every task (row inserted on task creation, cannot leave).
- The task creator, if a MEMBER, is added as participant on creation.
- Any project member can join or leave a task (except OWNER leaving). Nobody removes other participants.
- Only participants can start, stop or complete a task.

## 12. Expenses

Fields: description* (≤ 200), amount* (≥ 0, EUR), expenseDate* (date), notes, taskId (optional, must belong to the same project).
- Parts total = Σ quantity × unitPrice of priced PART items in the car's COMPLETED tasks (rounded half-up to cents). Tools never count.
- Total invested = `initialCost + partsTotal + Σ expenses.amount`. Computed by the backend.
- Money uses exact decimals (DECIMAL / BigDecimal), never floats. Single currency: EUR.

## 13. Permission matrix

| Action | OWNER | MEMBER |
|---|:-:|:-:|
| View car, tasks, items, members, expenses, calendar | ✅ | ✅ |
| Edit car data, color, initial cost, images | ✅ | ❌ |
| Delete car | ✅ | ❌ |
| Create / edit / reorder tasks | ✅ | ✅ |
| Delete task | ✅ | ❌ |
| Create / edit / delete items, tick availability | ✅ | ✅ |
| Schedule / reschedule / unschedule | ✅ | ✅ |
| Join / leave task | always participant | ✅ |
| Start / stop / complete task | if participant (always) | if participant |
| Create / revoke invitations, list invitations | ✅ | ❌ |
| Remove member | ✅ | ❌ |
| Leave car | ❌ | ✅ |
| Create / edit / delete expenses | ✅ | ❌ |

Non-members get **404** `PROJECT_NOT_FOUND` for any project resource (don't reveal existence). Routes addressed by a child id (e.g. `/tasks/{taskId}`) answer that resource's own 404 (`TASK_NOT_FOUND`), the same as for a missing one (D-39).
Members attempting owner-only actions get **403** `PROJECT_OWNER_REQUIRED`.
