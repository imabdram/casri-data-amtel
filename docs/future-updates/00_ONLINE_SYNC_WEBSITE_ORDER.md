# Online account, database sync, and website — implementation order

Use this as the ordered index for online features. Complete one phase at a time. Do not ask an implementation agent to build the whole online system in one task.

## Fixed decisions and recommendations

- The app's core SMS, local data, and SIM/USSD workflow remains usable offline.
- Recommended login: one verified email/password account shared by the Android app and website, handled by a managed identity provider. Neon does not store passwords.
- Android and browser clients call an authenticated backend API. Neither connects to Neon with database credentials.
- Room remains the phone's local operating database; durable outbox/cursor sync catches up after disconnection.
- Ordinary sync events never trigger USSD. Only authenticated commands created through the Casri management website/backend can request a recharge; the phone validates the command and requires local confirmation.
- Realtime/push is a wake-up hint, not the source of truth. Durable server records and client cursors recover missed notifications.

## Ordered phases

| Phase | Deliverable | Read only these plans | Exit condition |
|---:|---|---|---|
| 1 | Approve account, privacy, and operator roles | [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), [Privacy](07-privacy/00_PRIVACY_AND_DATA_DELETION.md) | Account ownership, shared login, recovery, MFA, roles, retention, export/deletion decisions recorded |
| 2 | Define API and data contract | [Database plan](08-data-backend/00_DATABASE_PLAN.md), [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md) | Entity IDs, fields, conflict rules, API operations, tenant isolation, cursors, idempotency agreed |
| 3 | Design Neon schema and backend security | [Database plan](08-data-backend/00_DATABASE_PLAN.md) | Schema, account constraints, indexes, authorization, backup/recovery, and isolation tests reviewed |
| 4 | Add local sync groundwork | [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Explicit Room migrations, stable IDs, local outbox, cursor, retry and conflict tests pass; networking can still be disabled |
| 5 | Implement account sign-in on Android | [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md) | Shared identity login/logout/recovery, secure token storage, account switching and offline local use verified |
| 6 | Implement authenticated backend and initial sync | [Database plan](08-data-backend/00_DATABASE_PLAN.md), [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md) | Account-scoped upload/pull, idempotent retries, cursors, deletion and isolation tests pass |
| 7 | Add fast update delivery and connection status | [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Open app reflects server changes without restart; status and reconnect work; target latency measured rather than assumed |
| 8 | Build website sign-in and read-only management | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md) | Website can safely view its account's customers and transactions; cross-account access tests pass |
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
