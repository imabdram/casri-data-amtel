# Backend and data

## What remains on the server

| Item | Location | State |
|------|----------|-------|
| Recharge-request API | `admin-web/src/app/api/mobile/recharge-requests/route.ts` | Present, authenticated, unused by the app. |
| Request validation | `admin-web/src/lib/mobile-recharge-contract.mjs` | Present. |
| Contract tests | `admin-web/test/mobile-recharge-contract.test.mjs` | Present. |
| Queue table | `database/migrations/0005_recharge_requests.sql` -> `app.recharge_requests` | Present in environments where the migration was applied. |

The route and table were deliberately kept:

- They are part of the shared backend, not the Android app.
- Keeping them means restoring the feature does not require a database migration or an
  API deploy.
- They cannot move money: the server never executes USSD and stores no phone numbers,
  SMS bodies, PINs or USSD strings. Without an app polling and claiming requests, a
  request just expires.

If you want them gone as well: delete the route, the contract helpers and their tests,
then add a migration such as
`DROP TABLE IF EXISTS app.recharge_requests;` (after confirming no old client is still
using it). Keep a copy in git history and update this document.

## Table shape (0005)

`id`, `account_id`, `requested_by_device_id`, `target_device_id`,
`transaction_sync_id`, `expected_updated_at`, `status`
(`PENDING|CLAIMED|ACCEPTED|REJECTED|EXPIRED|CANCELLED`), `message`,
`idempotency_key`, `expires_at`, `claimed_at`, `completed_at`, `created_at`,
`updated_at`. Unique on `(account_id, idempotency_key)`; one open request per
transaction.

The table holds no customer payment data - only routing IDs, a transaction sync UUID,
a local `updatedAt` number and lifecycle state.

## Leftover local data on phones

- `cdar_preferred_recharge_device_id` (DataStore): no longer read or written. It is
  harmless and would be reused if the feature is restored.
- The `app.recharge_requests` rows: nothing on the phone reads them now.
- `wallet_balances`, transactions and sync state are unaffected.
