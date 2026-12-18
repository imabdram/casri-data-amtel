# Remote management website

Status: **Future planning — the protected admin website and account/device APIs are implemented; the operator-facing customer website and remote recharge controls are not implemented**

## Open questions before operator website implementation

1. Choose the web/API hosting split and auth deployment after the Better Auth prototype.
2. Define the first operator website release scope: read-only customers/transactions only, or customer edits as well.
3. Decide website field masking and which roles/actions can view payment and phone details.
4. **(Settled 2026-12-15)** Website customer edits use the same latest-edit-wins policy as Android: compare `updatedAt`, then `entityVersion` or server sequence; website edits must send both fields. Deletes use tombstones.
5. Define the device selection and user experience for any future recharge request when zero, one, or many devices are eligible.
6. Decide whether the initial online website release includes any recharge request capability; default plan is no, until a separately approved safety phase.
7. Confirm operational status semantics, notification channel, audit retention, and user-facing behavior when phones are offline or background-restricted.

Settled choices: the site uses the authenticated backend and never connects directly to Neon; operator account data is isolated; realtime is only a hint; a website recharge request cannot execute USSD and requires phone-side validation and confirmation. Customer edits conflict-handle with latest-edit-wins using `updatedAt`/version, and authorized devices can be listed and revoked without exposing SIM subscription IDs.

## Goal

Build a simple website that lets an authorized operator manage the app from another location. The website and Android app use the same account, and the website shows changes promptly on the phone without requiring the user to close and reopen the app.

The app's normal workflow must remain fully usable offline. Website management and cross-device updates require internet on the website, backend, and phone. When the phone is offline, it must continue using its local Room data and show that remote changes or commands are waiting for connection.

## Planned website functions

- Sign in with the same username-or-email/password account used by the app, through the shared managed identity service; never authenticate directly against Neon.
- Add, edit, enable, disable, and search customers.
- View transactions, failed transactions, unknown payments, and transaction details.
- Request a retry/recharge for an eligible failed transaction, subject to the safety decision below.
- See whether the phone/app is online, its last contact time, and whether requested changes are pending, delivered, or failed.
- Show clear per-action results and avoid suggesting that a request succeeded until the phone confirms it.

## Architecture outline

```text
Web browser ── authenticated HTTPS ── Backend/API ── Neon PostgreSQL
                                             │
                                   realtime event / push hint
                                             │
                                      Android app
                                             │
                                      Local Room DB
                                             │
                                local validation + SIM/USSD
```

The browser and Android app must never connect directly to Neon using a privileged database credential. The backend authenticates every request and enforces account ownership. Neon stores durable shared records and pending command state. The Android app continues to treat Room as its local operating store and applies server changes into Room, which should update the open UI through its existing database flows.

For prompt delivery, use a realtime channel or push notification only as a wake-up hint, with a durable server-side command queue as the source of truth. The app fetches pending work over its authenticated API, acknowledges receipt and final outcome, and retries safely after reconnection. Push delivery is best-effort; it must not be the only copy of a command. The backend should target near-immediate delivery on a connected device, while showing queued/waiting status if Android background limits or connectivity delay delivery.

## Live data and connection status

- Apply customer changes to the server and return an event/version to the app; update the website and app views when each side observes the change.
- Prefer server-sent events/WebSocket or an equivalent supported realtime mechanism for active screens, with cursor-based polling/reconnect as a recovery path.
- Keep a durable event cursor and reconnect from the last acknowledged point so brief disconnections do not lose updates.
- Define app status as **Online**, **Offline**, or **Syncing**, and display last successful contact time. Distinguish phone connectivity from backend reachability.
- Show pending counts and the status of each website action. A server accepting a request means queued, not executed.
- Preserve offline edits in a local outbox. When both website and app edit the same customer, the newer `updatedAt` wins (tie-break by `entityVersion`/server sequence); deletes use tombstones.

## Website-only remote recharge requests

Product direction: the phone may accept remote USSD/recharge requests **only from this project's authenticated management website**, using the same account and backend/database. No other app, website, database client, generic sync event, or unauthenticated source may create an executable request. The shared database is storage, not authentication: the phone must receive requests through the trusted backend API and verify the account, website command type, device authorization, and request integrity. This future direction supersedes the earlier blanket wording that no remote request may ever be accepted; ordinary sync events still cannot initiate USSD.

Treat a website action as a **recharge request**, not a direct USSD instruction:

1. The website submits an authenticated, account-scoped request referencing a specific eligible transaction/customer and bundle. The backend stores it durably with a unique idempotency ID and expiry.
2. The phone receives a wake-up hint or discovers the request during sync. It validates account ownership, the approved website/backend command path, device authorization, expiry, transaction state, duplicate status, customer, bundle, and local settings. Requests from any other source are rejected.
3. The phone shows a local confirmation overlay with customer, number, bundle, amount, and website request origin, and requires the phone operator to confirm before USSD. Any unattended execution policy requires a separate explicit decision.
4. Only the phone executes USSD through its local SIM and existing safeguards. The website/backend cannot execute USSD and remote data cannot bypass local duplicate protection.
5. The phone reports accepted, rejected, expired, sending, confirmed, or failed status. Retries use the same request ID and cannot create a second recharge.

Test command replay, expiry, revoked accounts/devices, offline delivery, duplicate requests, wrong SIM, changed transaction state, and cancellation using simulated data only. Never run a real transaction during automated tests.

## Authentication and security

- Reuse one managed identity service for app and website password sign-in; do not create separate accounts or duplicate password storage in app-owned tables. Better Auth stores its own password hashes in Neon Auth.
- Do not require email verification or send setup/reset email. Admins set initial passwords; users must change them at first sign-in. Password resets are admin-set initial passwords with the same forced-change step.
- Require secure sessions, rate limits, and revocation of lost devices/sessions. Add MFA as later hardening before remote recharge controls.
- Enforce authorization and account/tenant isolation in the backend for every customer, transaction, and command operation.
- Use role permissions for viewing financial records, editing customers, and requesting recharges; log sensitive actions with actor and time.
- Protect transport with HTTPS, store secrets only on the backend, and never embed Neon credentials in web assets or the Android APK.
- Minimize website exposure of phone and payment details; avoid raw SMS content and PINs.

## Suggested implementation phases

1. Define account ownership, roles, approved website/backend identity, realtime expectations, and the local confirmation policy for website recharge requests.
2. Define API/data contracts, durable event and command schemas, idempotency, expiry, and account-isolation tests.
3. Build backend/authentication and website read-only customer/transaction views.
4. Add customer editing and reliable Room propagation using latest-edit-wins (`updatedAt`/version), tombstones, conflict tests, and visible connection state.
5. Add command queue and phone acknowledgement/status reporting; initially keep recharge requests behind local confirmation if approved.
6. Measure delivery latency and reliability under connected, backgrounded, battery-restricted, offline, and reconnecting phone conditions.

Coordinate this plan with [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md), [Multi-device sync and fast synchronization](../09-sync/00_MULTI_DEVICE_FAST_SYNC.md), and [Privacy, retention, and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md).
