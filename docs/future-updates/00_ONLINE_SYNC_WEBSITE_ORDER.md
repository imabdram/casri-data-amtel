# Online account, database sync, and website — implementation order

Use this as the ordered index for online features. Complete one phase at a time. Do not ask an implementation agent to build the whole online system in one task.

## Readiness snapshot — what is missing

The Android app is still local-first: Room handles customer and transaction data, SMS matching, and USSD. Its only current online feature is the user-triggered GitHub release check. There is no sign-in, shared API, Neon database, data synchronization, registered-device service, or admin/user website implementation. The Vercel document describes deployment setup only; the `admin-web/` and `user-web/` applications do not exist yet.

The project already has detailed designs for these features. The items below are the gates that remain before implementation can safely start:

1. **Choose the service stack.** Complete the Better Auth prototype and decide managed or self-managed auth plus where the authenticated API runs.
2. **Approve cloud data and privacy rules.** Map each Room field to a cloud allowlist, retention period, export, deletion, backup, and region policy. PINs, raw SMS, auth tokens, and physical SIM subscription IDs stay device-local.
3. **Define first sign-in and migration.** Decide how existing local-only records from one or two phones are assigned to the first account and how duplicates are reconciled before upload.
4. **Lock the sync contract.** Specify stable IDs, event versions, idempotency, cursor acknowledgement, deletion tombstones, concurrent offline edits, and account-switch behavior.
5. **Prevent duplicate cross-phone sends.** Define server claims/leases and recovery for ambiguous outcomes. Ordinary sync must never start USSD; cross-phone recharge handoff remains a separate gated feature.
6. **Assign production operations.** Name who owns deployments and credentials, database backups/restore drills, monitoring, incident response, rollout pause/rollback, and account recovery.

## Recommended first online release

Start with one operator account and at most two phones. Keep Room as the working database and require a deliberate **Sync now** action (with connectivity-triggered retry) before adding realtime behavior. Sync approved customer records first, then structured payment/transaction history after the privacy allowlist and transaction-idempotency rules are approved. Do not include website editing or website recharge commands in this first sync release.

The first release is ready only when both phones can work offline, reconnect and converge without duplicate records, enforce account isolation, recover from interrupted batches, and show pending/synced/error states. Verify that no ordinary sync path can queue or send a recharge. Then add a read-only website, customer editing, faster update delivery, and—last—separately authorized website recharge requests with local phone confirmation.

## Open questions before online migration

1. Complete the Better Auth prototype and choose Neon-managed vs self-managed Better Auth and the API hosting location.
2. Approve the field-by-field cloud data allowlist, retention, export, and deletion policy.
3. Decide initial migration behavior for existing local-only customer/transaction data, including data already present on both phones.
4. Finalize offline edit/delete conflict rules and the shared transaction send-claim protocol.
5. Confirm device capability freshness and what happens when an Amtel SIM is removed or a phone is offline.
6. Decide which sync triggers ship first: manual/connectivity sync, background sync, Realtime, or staged rollout.
7. Define production monitoring, rollback/pause procedures, backup/restore drills, and who operates the backend.

Settled choices: one operator per account; up to two authorized phones; admin-only account creation after private first-admin bootstrap; username/password with verified-email recovery; Room-first offline behavior; PIN/raw SMS and physical SIM subscription IDs remain local; role-level device SIM capabilities are shared; ordinary sync never initiates USSD.

## Fixed decisions and recommendations

- The app's core SMS, local data, and SIM/USSD workflow remains usable offline.
- Planned login: username + password, with a verified recovery email. No public self-registration; the protected admin website creates operator accounts. Better Auth is the leading prototype candidate, not yet selected; see [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md) for bootstrap, operator invitation, username-based recovery, Android token, and two-device requirements. Neon does not store passwords.
- Chosen first-admin bootstrap: one-time command through private backend-host access; it sends a private setup link, then is disabled after the admin completes setup. No public first-admin registration page.
- Android and browser clients call an authenticated backend API. Neither connects to Neon with database credentials.
- Room remains the phone's local operating database; durable outbox/cursor sync catches up after disconnection.
- Ordinary sync events never trigger USSD. Only authenticated commands created through the Casri management website/backend can request a recharge; the phone validates the command and requires local confirmation.
- Realtime/push is a wake-up hint, not the source of truth. Durable server records and client cursors recover missed notifications.

## Ordered phases

| Phase | Deliverable | Read only these plans | Exit condition |
|---:|---|---|---|
| 1 | Prototype authentication and approve account/privacy rules | [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), [Privacy](07-privacy/00_PRIVACY_AND_DATA_DELETION.md) | Username login, admin bootstrap/operator creation, verified-email recovery, Android session handling, two-phone limit, ownership, retention, export/deletion decisions reviewed |
| 2 | Define API and data contract | [Database plan](08-data-backend/00_DATABASE_PLAN.md), [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Sync implementation plan](08-data-backend/02_SYNC_IMPLEMENTATION_PLAN.md) | Entity IDs, fields, conflict rules, API operations, tenant isolation, cursors, idempotency agreed |
| 3 | Design Neon schema and backend security | [Database plan](08-data-backend/00_DATABASE_PLAN.md) | Schema, account constraints, indexes, authorization, backup/recovery, and isolation tests reviewed |
| 4 | Add local sync groundwork | [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Explicit Room migrations, stable IDs, local outbox, cursor, retry and conflict tests pass; networking can still be disabled |
| 4a | Add per-phone SIM role setup | [Multi-phone setup and SIM roles](06-accounts/01_MULTI_PHONE_SIM_SETUP.md) | Each authorized phone independently selects its Amtel sending SIM and provider payment SMS SIMs, with an explicit not-on-this-device option; no SIM selection is shared across devices |
| 5 | Implement admin account creation and account sign-in | [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), [Admin dashboard](10-website/01_ADMIN_DASHBOARD_PLAN.md) | Protected admin bootstrap, Vercel admin dashboard, operator invitation, shared website/Android username login and recovery, secure token storage, two-phone device controls, account switching and offline local use verified |
| 6 | Implement authenticated backend and initial sync | [Database plan](08-data-backend/00_DATABASE_PLAN.md), [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Sync implementation plan](08-data-backend/02_SYNC_IMPLEMENTATION_PLAN.md) | Account-scoped upload/pull, idempotent retries, cursors, deletion and isolation tests pass |
| 7 | Add fast update delivery and connection status | [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Open app reflects server changes without restart; status and reconnect work; target latency measured rather than assumed |
| 8 | Build operator website sign-in and read-only management | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), [Admin dashboard](10-website/01_ADMIN_DASHBOARD_PLAN.md) | Website can safely view its account's customers and transactions; cross-account access tests pass |
| 9 | Add website customer editing and live propagation | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Website edits appear in Room/UI promptly; offline conflicts and retry are handled |
| 10 | Add website-only recharge request queue | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Database plan](08-data-backend/00_DATABASE_PLAN.md) | Phone accepts only authenticated website/backend command records, checks expiry/device/account/duplicates, requires local confirmation, and reports final outcome |
| 11 | Roll out gradually and verify operations | [Privacy](07-privacy/00_PRIVACY_AND_DATA_DELETION.md), [Release testing](03-release-operations/00_RELEASE_TESTING_AND_ROLLBACK.md), [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md) | Opt-in rollout, monitoring, deletion/export, incident handling, latency/reliability and offline recovery verified |

## Rules for each phase

1. Read `TASKS.md`; create one bounded task with acceptance criteria.
2. Give the coding agent this index plus only the plan files listed for that phase and relevant source files.
3. Keep credentials, SMS contents, PINs, and production data out of prompts, logs, and tests.
4. Use simulated accounts/data. Never send real recharge requests during automated tests.
5. Update `TASKS.md` and the relevant architecture/schema/privacy docs when a phase is completed.
6. Do not continue to the next phase while its exit condition is unmet.

## Latency expectation

Aim for common small edits to appear on another active, connected device within five seconds at the 95th percentile, then measure. Android may delay background work under power-saving conditions, so display pending/offline status and never promise instant delivery while the phone is disconnected or asleep.
