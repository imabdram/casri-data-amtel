# Website App Control Plan

Status: **plan only (not implemented)**.  
Date: 2026-12-31 (updated 2027-01-01).

## Goal

Add a new website that lets an authorized operator/admin **see and control** the casri data amtel Android app from a browser, while keeping the phone safe and usable offline.

## Deployment choice (decided)

- **New website:** yes (new UI, better dashboard/control pages).
- **Suggested domain / Vercel project:** `casri-data-control.vercel.app` (project name `casri-data-control`). If taken, use the closest available Vercel name.
- **Backend:** keep the existing `admin-web` backend/API (same server logic). Do not run two different backends against the same database.
- **Database:** keep the same Neon database. No new database.
- **APK:** no APK change needed as long as the app keeps using the existing backend URL. Old APKs keep working.
- **Migration:** move admin/control pages to the new website slowly, test each page, keep old website as short backup, then turn old site off.
- **Old website/admin access:** keep the old website working for creating users/operators and other admin tasks until the new website has those pages working and tested. Do not turn it off early.
- **New APKs:** after the website is done (and any Android-side features are done), build and release new APKs. Old APKs stay safe and keep working with the existing backend; they just won't get new app features.
- **Auth note:** new website domain must be configured for trusted origin/CORS/auth before sign-in works.
- **Login:** users sign in with the same username and password as the app (same Better Auth backend and same accounts).

## What "control the app" means (scope)

### Phase A - visibility and safe remote settings (first)

Website can:

- See account dashboard: device online/last-seen status, sync health, pending/blocked outbox counts reported by device, wallet balance snapshot, today's totals.
- See customers, transactions, unknown payments, and ignored numbers (read-only first, then controlled edits).
- Change safe account/app settings remotely:
  - master auto-recharge on/off
  - external review window
  - SMS sender lists / parser toggles (only if needed; prefer device-local)
  - operator notes / labels
- Send app commands that do **not** spend money:
  - "sync now"
  - "resync everything" (explicit confirmation)
  - "export/backup reminder" (notification)
  - revoke/remove a device (already exists; keep)

### Phase B - controlled data management

Website can:

- Create/edit/disable/delete customers (server event -> device applies through existing sync rules).
- Resolve unknown payments (ignore / link to customer / mark reviewed) with an audit trail.
- Manage ignored numbers.
- View/export reports (daily totals, per-customer history, failed/uncertain transactions).

### Phase C - money-moving actions (only after Phase A/B are proven)

Website can request actions that may spend money. The phone executes locally (server never sends USSD):

- Queue a manual recharge for a specific customer/amount.
- Retry/approve a review transaction.

**User decision:** no approval/confirmation step required on the phone for website actions. This is risky (a wrong/mistaken command can spend money automatically), so commands must be tightly authorized, logged, short-lived, and easy to cancel.

No website action may send USSD directly. The phone that holds the Amtel card and payment wallet remains the executor.

## Non-goals / safety rules

- No raw SMS body, no Amtel PIN, no SIM subscription IDs, no auth secrets stored on the website or in sync payloads.
- No remote USSD execution from the server. Server stores *requests/commands*, Android executes after local gates pass.
- **Money movement safety (user-confirmed choice):** no phone confirmation screen for website actions. Because this is risky, money commands must be account/device authorized, audited, idempotent, short-lived (expire quickly), target one device only, and cancellable before pickup.
- Core SMS/USSD/recharge keeps working offline.
- Account isolation: every query/command scoped by `account_id` and authorized session/device.
- Device removal/revocation keeps existing behavior (stop automation, clear local data after safe settle).

## Current gaps (why this needs app + web work)

1. **Website is admin-focused.** It manages operators/devices but has no operator dashboard for customers/transactions/controls.
2. **Sync is mostly one-way for control.** Devices upload data; website cannot issue durable commands except device revoke.
3. **No command queue.** There is no generic "do this on device" model with ack/status.
4. **No remote-safe settings model.** Master switch/review window are local DataStore settings, not account-level synced settings.
5. **Customer edits from web are out of scope today.** Sync apply rules exist, but web edit UX, validation, and audit are missing.
6. **Money actions need a request/approval workflow.** The old `recharge_requests` backend route exists but the app no longer uses it and it lacks the new safety/ack flow.

## Proposed design

### 1) Command / request model (server)

Add account-scoped tables (new migration, do not rewrite applied migrations):

- `app.device_commands`
  - `command_id` UUID PK, `account_id`, `target_device_id` nullable (null = any active device / primary device)
  - `type` (`sync_now`, `resync`, `set_setting`, `customer_upsert`, `queue_recharge`, etc.)
  - `payload_json` JSONB (strict allowlist per type)
  - `status` (`pending`, `delivered`, `acked`, `done`, `failed`, `cancelled`, `expired`)
  - `created_by_user_id`, `created_at`, `expires_at`, `acked_at`, `done_at`, `error_code`
- `app.device_command_results` or result fields on command row for small audited outcomes.
- optional `app.account_settings` for account-level defaults (master switch, review window).

API (authenticated):

- `POST /api/mobile/commands/pull` - device pulls pending commands (device-authenticated).
- `POST /api/mobile/commands/ack` - device reports delivered/done/failed.
- `POST /api/admin/...` or operator web routes to create/list/cancel commands.

Rules:

- Idempotent by `command_id`.
- Device only accepts commands for its own account/device.
- Expire dangerous commands quickly (recharge request default short TTL).
- Audit who created/cancelled each command.

### 2) Android changes

**Data / network**

- Add `DeviceCommandRepository` + DTOs for pull/ack.
- Extend sync loop: after event sync, pull commands; or separate lightweight command poll.
- Add Room table or DataStore cursor for last command poll / applied command IDs (idempotency).
- Reuse WorkManager periodic job for command pull when online; foreground pull when app/account screen is active.

**Command handlers (small, explicit handlers)**

- `SyncNowHandler` -> call existing `CustomerSyncRepository.syncNow()`.
- `ResyncHandler` -> call existing resync flow (requires command flag confirming user intent from web).
- `SetSettingHandler` -> only allowlisted settings; apply to DataStore; record result.
- `CustomerUpsertHandler` -> validate and write through existing repository/outbox path so normal sync applies.
- `QueueRechargeHandler` -> create local pending confirmation / transaction flow; never call USSD directly.

**UI**

- Account screen: show "Remote control" status (last command check, pending commands applied).
- Transactions/customers: surface "Requested from website" origin label when applicable.
- For money commands: persistent notification + confirmation dialog using existing recharge confirmation UI.

**Safety**

- Reject command if signed out, device revoked, wrong account, or required password change.
- Money commands require device to be the executing device (has Amtel SIM role / ready) and local master/permission gates.
- Log command outcomes locally (sanitized) for support.

### 3) Website changes (new website UI)

**Pages**

- `/dashboard` - account overview cards (devices, sync, balances, today's counts).
- `/customers` - list/search/edit/disable; import/export stays compatible with CSV rules.
- `/transactions` - read-only list/filter; review actions become commands in Phase C.
- `/unknown-payments` - resolve/link/ignore.
- `/devices` - existing management plus command status.
- `/settings` - safe remote settings.

**Auth/roles**

- Keep admin role for operator management.
- Add operator role access to own-account dashboard (not cross-account unless admin).
- Server-side authorization on every route; no client-only hiding.

**UX**

- Clear status badges: `Pending on phone`, `Applied`, `Failed`, `Expired`.
- Dangerous actions require typed confirmation.
- Show "Phone executes money actions" warning on recharge controls.
- Mobile responsive: works well on phone and computer (simple layout, readable tables/cards, easy tap targets).
- Fast and light: load quickly, keep pages simple, avoid heavy effects, and use paging/search so big lists don’t feel slow.

### 4) Data flow examples

**Safe setting**

1. Admin changes master switch on web.
2. Web inserts `set_setting` command.
3. Phone pulls command, validates, updates local DataStore, acks `done`.
4. Web shows applied + timestamp.

**Remote recharge request (Phase C)**

1. Admin clicks "Queue recharge" for customer + amount.
2. Web inserts `queue_recharge` command with TTL.
3. Phone pulls command, stores pending request, notifies operator.
4. Operator confirms on phone -> existing `ExecuteRechargeUseCase` / USSD queue runs.
5. Phone acks result (`done` with transaction id, or `failed/cancelled/expired`).
6. Web shows final status from transaction sync/command result.

## App changes checklist (implementation)

- [ ] Add command DTOs and repository in `data/online/`.
- [ ] Add command pull/ack API routes in existing `admin-web` backend.
- [ ] Add DB migration for commands/settings/audit.
- [ ] Add WorkManager + foreground command poll.
- [ ] Add command handlers with allowlist validation.
- [ ] Add account/device status reporting payload (safe fields only).
- [ ] Build new website UI and connect it to existing backend/API.
- [ ] Configure new website domain for auth/CORS/trusted origin.
- [ ] Add operator dashboard pages and role checks.
- [ ] Add customer/unknown-payment web edit flows backed by sync events.
- [ ] Add recharge-request workflow reusing existing USSD confirmation path.
- [ ] Add tests: command parsing/validation, idempotency, auth/account isolation, expired commands, money-command confirmation, revoked-device rejection.
- [ ] Update docs: `ARCHITECTURE.md`, `DECISIONS.md`, `README.md`, `CHANGELOG.md`, `docs/WEBSITE_DEPLOYMENT.md`.

## Security and privacy checklist

- [ ] Server-side authz for every command and data route.
- [ ] Rate limit command creation and auth endpoints.
- [ ] Strict JSON schema / allowlist per command type; reject unknown fields.
- [ ] No secrets/PII leakage in logs.
- [ ] CSRF/origin checks for browser mutation routes.
- [ ] Audit log for admin/operator actions.
- [ ] Confirm account/device ownership before enqueueing command.
- [ ] Do not expose installation IDs, SIM IDs, raw SMS, or PIN.

## Test plan

- Unit tests: command validation, idempotent ack, expired/revoked/device-mismatch handling.
- Integration tests: web route auth/account isolation; command pull/ack; sync applies web-created customer edits.
- Android instrumented tests: command handler updates local state; recharge command creates pending confirmation only.
- Manual (authorized test account/device only): offline phone receives command after reconnect; revoked device rejects commands; recharge request requires phone confirmation and uses normal USSD flow.
- Never run real money USSD during automated tests.

## Rollout order

1. Ship read-only dashboard (uses existing sync data).
2. Ship safe commands (`sync_now`, settings).
3. Ship web customer/unknown-payment management.
4. Ship money-request workflow behind feature flag.
5. Enable for one test operator/device, then expand.

## Decisions (confirmed)

- **Who can control:** each user controls only their own account. Admin does not control other users' accounts from normal control pages (admin still manages users/operators as before).
- **Which device gets commands:** user chooses the command device in app settings (one device, or all devices for safe commands). Default/fallback = last login active device for that account. Do not auto-switch the selected command device until the user changes it manually; if the selected device is unavailable/removed, fall back to the last login active device.
- **Money command target:** money commands always go to one device only (the selected command device, or fallback last login active device). Never send the same money command to all devices.
- **Logout/device behavior:** confirmed. When a user logs out, the device is auto-removed from the account's active device list and all local app data is removed (customers, transactions, unknown payments, outbox, PIN, SIM/settings, everything). Wipe happens only after safe settle (no wipe while USSD/queued/sending/awaiting-confirmation work is active) and must not leave orphaned access.
- **Money actions from website:** yes, all money actions allowed in phase C (queue recharge, retry/approve review). Phone executes locally and server never sends USSD. **No phone confirmation/approval required** (user decision; risky — use strict auth, audit, one-device target, short expiry, cancel).
- **Settings:** support everything possible safely: account-default settings + device-local settings/override where needed (command device choice is device-local; master switch/review defaults can be account-level with clear device behavior).
- **Settings apply timing:** simple — settings/commands apply when the phone syncs/checks in.
- **Background sync:** app must sync automatically even when closed (WorkManager/background checks as OS allows) so website control works. Add push notifications later for faster command pickup.

## Decisions (confirmed, details)

- **Money command expiry:** 20 minutes, covering the phone's 15-minute background sync (push notifications are still future work). Safe commands use the same 20-minute window.
- **Phone confirmation:** none. Website actions do not need approval/confirmation on the phone (user decision). Keep strict safety controls: one-device money target, audit log, idempotency, expiry, and cancel.

## Open decisions

- None right now (confirm before implementation if requirements change).
