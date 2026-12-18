# Future Neon/PostgreSQL synchronization

Status (refreshed 2026-12-17): **Development and production customer-sync foundations, authenticated API, Android outbox/pull/background sync, and admin website deployment are implemented; other entities and full rollout verification remain pending.**

## Open questions before backend implementation

1. Username/password UX is resolved with a Vercel server-side username-to-email resolver.
2. Verify the intended Neon project/branch, rotate the database credential shared in chat, and provision separate development/staging data before production.
3. Configure the trusted Vercel origins and production environment values. Email verification and setup/reset emails are not part of this project.
4. Approve exact schema fields, data retention, encryption, account export/deletion, and backup/restore procedures.
5. Keep atomic device registration/revocation idempotent by installation ID with no active-device count limit.
6. Finalize upload/pull API shapes, cursor advancement, idempotency, event ordering, and schema version compatibility.
7. Define transaction conflict/send-claim semantics so two phones cannot send the same shared eligible transaction.
8. Decide initial-sync behavior for existing Room data and data already present on both phones.
9. Confirm whether Realtime is first-release scope or a later wake-up optimization.

Settled choices: Neon Postgres and Neon Managed Better Auth; Vercel server routes provide the authenticated application API; Neon stays behind that API; Room remains local-first; one operator owns an account with no device-count limit; PINs/raw SMS and physical SIM subscription IDs are not uploaded; role-level device capabilities are synchronized. Customer conflicts use latest-edit-wins via `updatedAt` with version/sequence tie-break; website edits must use the same fields; deletes remain tombstones. The Amtel PIN is masked/encrypted locally, raw SMS is cleared locally after 30 days, and background customer sync uses WorkManager without invoking USSD. Do not reuse a database credential exposed in chat.

## Current implementation snapshot (2026-12-15)

- Development Neon branch has migrations `0001`–`0003`; Managed Better Auth is enabled.
- The customer sync API validates a strict allowlist, enforces account/device scope, stores idempotent events, and returns ordered events with a cursor. The Android app has stable customer UUIDs, an atomic Room outbox, cursor application, tombstones, device restriction handling, and WorkManager background sync.
- Current cloud sync covers customers only. Transactions/payment facts, unknown payments, external recharges, ignored numbers, website customer editing, realtime hints, and complete cross-device/device/production verification remain pending.
- The Amtel role state distinguishes “not on this device” from no SIM selection; an unselected or explicitly absent role blocks USSD, as does an off master switch. PIN is encrypted/masked locally and raw SMS cleanup is implemented; remaining hardening (full USSD timeout/recovery verification, broader conflict rollout, production sync rollout) still needs device/production validation.

The goal for a later version is to let each person or operator keep their app data associated with their own account, while preserving the app’s offline behavior. Neon would host PostgreSQL storage behind an authenticated sync API; the Android app would not connect directly to the database.

## Intended shape

```text
Android Room database (offline source of truth)
        |
        v
Local outbox and sync cursor
        |
        v
Authenticated sync API (customer sync implemented)
        |
        v
Neon PostgreSQL (development and production branches configured; rollout verification pending)
```

## Data ownership

Each synchronized record should eventually include:

- a stable UUID that is independent of the current Room numeric ID;
- an account/user or operator scope;
- `created_at`, `updated_at`, and `last_modified_by` values;
- an idempotency key or event ID for safe retries.

The account scope is essential: data from one person/user must never be returned to another person/user.

Candidate synchronized data includes customers, transactions, external recharges, unknown payments, ignored numbers, and bundle configuration. PINs, authentication secrets, and other sensitive device settings should remain local by default. Raw SMS text should not be synchronized by default.

## Required safeguards before implementation

1. Choose and approve the authentication/account model.
2. Define tenant isolation and authorization checks on every API operation.
3. Add a local outbox so changes made without internet are queued safely.
4. Use idempotent events and cursor-based pull so retries do not duplicate records.
5. Customer edit conflict handling is settled as latest-edit-wins using `updatedAt` plus version/sequence tie-break; append-only transaction-history conflict rules remain to be finalized.
6. Define encryption, retention, deletion/export, and recovery policies.
7. Keep ordinary data-sync events separate from recharge commands. Ordinary sync must never initiate or approve USSD. A future recharge request may be accepted only through the authenticated project website/backend command path described in [Remote management website](../10-website/00_REMOTE_MANAGEMENT_WEBSITE.md); reject all other sources and require local phone confirmation.
8. Add migration and sync tests using simulated data only.

## Suggested future implementation phases

- **Phase 1 — identity and data contract:** approve account ownership, stable IDs, API contract, and privacy model.
- **Phase 2 — local preparation:** add sync metadata/outbox and Room migrations without enabling network access.
- **Phase 3 — backend:** create the authenticated API and Neon schema with account isolation tests.
- **Phase 4 — controlled sync:** add opt-in background/manual sync, retry, conflict review, and observability.
- **Phase 5 — verification:** test offline recovery, duplicate prevention, account separation, deletion, and upgrade migrations.

No phase should begin until it has an approved task in `TASKS.md` and the relevant architecture, database, privacy, and security decisions are recorded.
