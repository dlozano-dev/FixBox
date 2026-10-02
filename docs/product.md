# FixBox — Product

Read this when: working on UX, screens, scope questions, or "is feature X in the MVP?".
For entities, permissions and state rules see `docs/domain.md`.

## 1. What FixBox is

A fast, mobile-first web app for managing work on cars with a small group of friends.
A **project is exactly one car**. Each car has tasks grouped into three fixed categories
(Exterior, Interior, Engine). Tasks list the parts and tools they need; once everything is
available the task becomes READY and can be scheduled on the app's own calendar.
Friends are invited to a car with a link and collaborate on its tasks.

Expected scale: ~3 users, ~5 cars, low traffic. It must still be built as a real product
(secure, tested, deployable), not a prototype.

## 2. Product principles

1. **Mobile first.** Primary device is a phone browser. Desktop must work well but is secondary.
2. **Fast.** Common actions (open car, switch category, tick an item, open task, schedule) must feel instant.
3. **Low friction.** Autosave, optimistic toggles, no "Are you sure?" for normal edits.
   Destructive actions (delete car, delete task, remove member) get one confirmation.
4. **Minimal, modern, iOS-inspired** look. Not an admin dashboard.
5. **Cheap to run.** No paid SaaS unless there is a concrete need. Target < 10 €/month in production.
6. **Backend is authoritative** for every rule and permission. The UI only reflects it.

## 3. MVP scope (v1)

| Area | In v1 |
|---|---|
| Accounts | Register (username, email, password), email verification, login, logout, forgot/reset password, change password |
| Profile | Avatar image (initials fallback), language (EN/ES), theme (System/Light/Dark) |
| Cars | Create / edit / delete, vehicle data, color, initial cost |
| Images | 4 slots per car: MAIN, EXTERIOR, INTERIOR, ENGINE, with in-browser cropper |
| Tasks | Create / edit / delete / reorder, category, priority, description, estimated duration |
| Task items | Parts and tools with quantity, price, URL, notes, availability checkbox |
| Readiness | Automatic READY when all items are available |
| Workflow | Schedule, reschedule, unschedule, start, stop, complete |
| Participants | Owner always participates, members join/leave tasks |
| Calendar | Global calendar (all my cars) + per-car calendar, month and week views |
| Collaboration | Invitation links, members list, remove member, leave car |
| Expenses | Per-car expenses, total invested = initial cost + parts of completed tasks + expenses |
| Dashboard | My cars + upcoming scheduled tasks |
| Live updates | Changes by friends appear within ~15 s without manual refresh (polling) |
| i18n | English (default) and Spanish |

## 4. Not in v1 (backlog — do NOT implement unless the roadmap says so)

- Task comments.
- Maintenance history records.
- Public user profiles.
- PWA / install to home screen.
- Notifications (in-app, web push, email reminders).
- `.ics` / Apple Calendar export; native iOS app (React Native + Expo later).
- Personal tool inventory (reusable tool list per user).
- Task photos or attachments, extra photo galleries.
- Budgets, multi-currency, search, activity feed, audit log.
- Offline mode (explicitly never, unless requirements change).
- License plate / VIN storage (explicitly never).

## 5. Screens and navigation

Mobile: fixed bottom navigation with **Home · Calendar · Me**. Desktop: left sidebar with the same items.

| Route | Screen |
|---|---|
| `/login`, `/register` | Auth |
| `/verify-email?token=` | Email verification result |
| `/forgot-password`, `/reset-password?token=` | Password recovery |
| `/invite/:token` | Invitation preview → "Join this car?" (works logged out; login/register returns here) |
| `/` | Dashboard: car cards (main image, brand model, year) + upcoming scheduled tasks (next 14 days) |
| `/projects/new` | Create car |
| `/projects/:projectId` | Car overview: main image, vehicle info, cost summary, category tabs, task list |
| `/projects/:projectId/edit` | Edit car data, color, images (owner) |
| `/projects/:projectId/members` | Members, invitation links |
| `/projects/:projectId/expenses` | Expenses list + add/edit |
| `/projects/:projectId/calendar` | Car calendar |
| `/tasks/:taskId` | Task detail (full page) |
| `/calendar` | Global calendar |
| `/me` | Profile: avatar, language, theme, change password, logout |

### Car overview
- Category tabs show the category image (EXTERIOR / INTERIOR / ENGINE slots) or an icon placeholder.
- Task list for the selected category, ordered manually. COMPLETED tasks hidden unless the "Completed" filter is on.
- Each task card: title, priority, status badge, items progress (e.g. 3/4), participant avatars, scheduled date if any.

### Task detail
- Title, description, category, priority, estimated duration — edited inline with autosave.
- Status with a clear reason when not ready ("Missing: Torque wrench").
- Parts and Tools sections: checkbox (optimistic), name, quantity, price, link, notes.
- Estimated parts cost (sum of quantity × unit price of PART items) — counts in the car's total invested once the task is completed (D-64).
- Participants with avatars + Join/Leave button.
- Action buttons depend on status: Schedule / Reschedule / Unschedule / Start / Stop / Complete.
- Scheduling uses a bottom sheet: date, start time, duration.

### Calendar
- Month and week views. Events use the car's color as accent. Tapping an event opens the task.
- No drag-and-drop rescheduling.

## 6. Visual design

- Primary theme **Light**; Dark fully supported; default = System.
- Palette: purple accent, black, white, neutral grays. All colors via design tokens (CSS variables).
- Car color is a small accent only (dots, borders, calendar events); it never affects text contrast.
- Rounded cards, generous spacing, large touch targets (≥ 44px), few font sizes.
- Subtle, fast animations; respect `prefers-reduced-motion`.
- Skeletons for loading, designed empty states ("No cars yet — add your first car"), friendly error states with retry.

## 7. Languages

English and Spanish. Default: browser language if Spanish, otherwise English. User can switch in `/me`; choice persists.
All user-facing text goes through i18n keys. Emails are sent in the user's saved language.
