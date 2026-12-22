# Dual-device recharge (removed) - documentation index

Status: **removed from the Android app on 2026-12-22.** The app now runs on one device
that holds both the Amtel card and the payment wallet (SAHAL, EVCPLUS, ZAAD or MYCASH).

This folder preserves everything needed to understand, audit or restore the feature.

## Why it was removed

The operator wants one phone to do all the work: receive the payment SMS and send the
Amtel USSD recharge from the same place. Forwarding a recharge to a second phone added a
network dependency, a second phone's SIM state, request claiming, status polling and a
remote queue path that could not be verified without two devices.

## What was kept

- Sign-in on unlimited devices and the Account -> Devices list (register, rename, remove).
- Customer/history **sync** and online backup through `app.sync_events` and the outbox.
- The local USSD queue, overlay, confirmation handling and all recharge safety gates.

Only the phone-to-phone **recharge command path** was removed.

## Documents

| File | Contents |
|------|----------|
| [01_REMOVED_CODE_INVENTORY.md](01_REMOVED_CODE_INVENTORY.md) | Every file, class, method, setting, string and test that was removed or changed, with what it did. |
| [02_RESTORE_GUIDE.md](02_RESTORE_GUIDE.md) | Step-by-step instructions to bring the feature back from git history. |
| [03_CURRENT_SINGLE_DEVICE_BEHAVIOR.md](03_CURRENT_SINGLE_DEVICE_BEHAVIOR.md) | How the app behaves now, and what an operator sees. |
| [04_BACKEND_AND_DATA.md](04_BACKEND_AND_DATA.md) | The server route, database table, leftover local settings and data handling. |

## Related existing docs

- `docs/features/dual-device-payment-sync/` - device-to-device **data sync** (still active).
- `ARCHITECTURE.md` - online architecture and sync.
- `DECISIONS.md` sections 15 and the superseded note - the original remote-recharge decision.
- `IMPLEMENTED_LOGIC.md`, `USSD_FLOW.md` - current SMS/USSD behavior.
- `database/migrations/0005_recharge_requests.sql` - the request queue schema.
- `admin-web/src/app/api/mobile/recharge-requests/route.ts` - the dormant API route.
