# Admin dashboard website build plan

Status: **Future planning — no admin website, backend, Neon database, or web authentication is implemented**

## Open questions before implementation

1. Final Better Auth deployment choice (Neon-managed or self-managed) after testing username login, admin-created users, recovery by username, Android sessions, and revocation.
2. Vercel server routes versus Neon Functions for the API, including deployment ownership, monitoring, and secret management.
3. Initial-admin emergency recovery and MFA policy.
4. Exact admin role permissions, account suspension behavior, and who besides the initial admin may create operators.
5. Email service, sender/domain setup, invitation expiry, resend limits, and recovery-email change process.
6. Exact operator metadata visible in the dashboard and audit-log retention.
7. Final Frankfurt region/service availability, production backup/restore plan, and rollout/rollback process.

Settled choices: first admin is created through a private one-time backend command and setup link; no public registration; admins create ordinary operator accounts; username/password login with verified-email recovery; one operator per account and a two-device maximum.

## Goal

Build the first web deliverable in the repository `imabdram/-casri-data-amtel-dashboard`, deployable on Vercel. Its initial purpose is to let a protected administrator create and manage ordinary operator accounts for the Android app. Later, the same product can add operator-facing customer and transaction views, then separately approved remote-recharge request management.

## Agreed direction

- Host the web application on Vercel and use Neon Postgres in AWS `eu-central-1` (Frankfurt) for shared backend data, subject to confirming the selected Neon product/add-ons are available in that region.
- Use Better Auth for the administrator's initial website sign-in, pending a small compatibility prototype. Do not store plaintext passwords or implement password hashing/session security from scratch.
- Administrators and operators are different authorization roles. Admin access is restricted to the private admin area. Ordinary operator accounts have no admin permissions and use the Android app; later they may sign in to a separate operator website area.
- No public registration. The first admin is provisioned through a one-time command from private backend-host access, which sends a private setup link and is disabled after successful setup.
- Admin-created operator accounts use username + password for login and a verified email for recovery. The admin website creates the identity and account, then emails a one-time setup link so the operator sets their own password.
- Keep the domain account/device schema independent of Better Auth's internal tables. Store an external auth subject mapping, not provider-specific session/password fields, so an auth-provider migration is possible.
- Android Room remains the local source of truth and must work offline after sign-in/initial sync. Neither Android nor browser code receives Neon connection credentials.
- The account model is one operator per account with a maximum of two authorized phones; backend registration enforces the cap.

## Target architecture

```text
Admin browser ── Vercel web app ── authenticated server routes/API ── Neon Postgres
                                           │                       ├─ Better Auth records
Android app ───────── HTTPS API ───────────┘                       └─ operator/app data
```

All privileged database access occurs server-side. Vercel server routes or a separately hosted API verify auth and role, enforce account isolation, and perform writes. Never expose a Neon URL, database password, Better Auth secret, email-provider key, or privileged token in browser JavaScript, Android resources, Git, or build logs. Realtime is only a change notification; durable outbox/events and cursors remain authoritative.

## Keep Better Auth replaceable

- Use Better Auth for credential verification, sessions, email verification/reset primitives, and admin identity where supported.
- Keep operator business accounts in application-owned `accounts`, `account_members`/identity-mapping, and `devices` tables. Store the auth provider and stable subject ID as an external identity mapping.
- Use application-owned account IDs (UUIDs) for customers, transactions, sync events, and ownership. Do not use Better Auth user IDs as foreign keys throughout the app schema.
- Put auth calls behind a small server-side `AuthService` boundary (`authenticate`, `createIdentity`, `sendSetup/reset`, `revokeSessions`, `getPrincipal`). Keep authorization/business rules in the app API, not provider callbacks or UI.
- Keep the first admin bootstrap and account-creation APIs narrow. Better Auth's admin plugin may help, but do not expose its generic admin endpoints to the browser unless each operation is intentionally authorized and audited.
- Prototype username/password, admin-created operator, email verification, username-based recovery, native Android token handling, and session/device revocation before selecting managed Neon Auth versus self-managed Better Auth.

## Phase 0 — Verify services and create a safe development environment

1. Confirm the Neon project `purple-block-45921644`, organization, Frankfurt region, and selected service availability. Do not paste the database connection string into source files or commit it.
2. Create separate development/staging and production branches/databases; use synthetic accounts and records in development.
3. Confirm Vercel project access and repository ownership, choose a deployment domain, and set HTTPS.
4. Decide whether Better Auth is Neon-managed or self-managed after the prototype. If self-managed, deploy it within the trusted server boundary and document who owns updates, monitoring, and incident response.
5. Configure secrets in Vercel/Neon secret storage, least-privilege database roles, backups/restore checks, and email delivery before creating real users.

## Phase 1 — Web and API skeleton

- Create a TypeScript web application in the specified repository with a responsive, accessible admin layout.
- Add Vercel deployment configuration, environment validation, CI/build checks, and a health/status endpoint that exposes no secrets.
- Add server-only database access and schema migrations. Browser routes call server endpoints; they never use a direct database connection.
- Add secure session cookies for the website, CSRF/origin protections as appropriate, secure headers, and rate limiting for authentication/admin operations.
- Add a clear **Admin** route separate from any future operator dashboard. Deny access by default.

## Phase 2 — First-admin bootstrap and admin login

1. Implement a private one-time server/CLI bootstrap command accessible only through trusted deployment access.
2. Command creates the first Better Auth admin identity and sends the owner a single-use, expiring setup link; owner chooses username/password and verifies email.
3. Permit the bootstrap only when no active admin exists, make it idempotent/safe against concurrent runs, and disable it after completion.
4. Admin login uses username + password, verified email for recovery, secure sessions, and MFA policy selected for administrators.
5. Add audit events for admin login failures/successes, user management, suspension, and device revocation without recording secrets or reset links.
6. Test that public requests cannot bootstrap or grant admin. Test authorization on server endpoints directly, not only hidden UI controls.

## Phase 3 — Admin-only operator account creation

Build the first dashboard screens:

- **Overview:** operator count, active/suspended counts, and basic service status; no unnecessary financial details.
- **Operators:** searchable paginated list with username, status, created date, and authorized-device count.
- **Create operator:** username, verified recovery email destination, and optional display name. Backend creates a distinct one-operator account and auth identity; sends an expiring, one-time setup link. Operator sets their own password. Never show or send a permanent password to the admin.
- **Operator details:** account status, email-verification/setup state, device capacity (`0/2`, `1/2`, `2/2`), and audit history.
- **Actions:** resend setup invitation with throttling, suspend/reactivate, and revoke sessions/devices after confirmation. All actions are server-authorized and audited.
- Prevent username/email enumeration in public-facing recovery responses. Admin screens may show only data necessary for account administration.

Application data schema should start with account/operator ownership and device records, then sync-owned domain tables according to the separate database contract. Enforce account scoping on every API query and use Postgres RLS as defense in depth where compatible with the backend roles.

## Phase 4 — Security, recovery, and operations

- Implement email verification, username-based password recovery to the verified address, one-use expiring tokens, generic responses, abuse throttles, and session revocation.
- A maximum of two active authorized phones per operator is enforced atomically in backend registration. Device removal revokes server access and frees a slot.
- Separate administrator credentials/role from operator identities and test for privilege escalation, insecure direct-object references, cross-account reads/writes, reset abuse, session theft/replay, and device-cap race conditions.
- Define operator data retention, export/deletion, backup/restore, admin lockout recovery, monitoring/alerts, and incident response before production.
- Verify Vercel logs and analytics never capture passwords, tokens, reset links, SMS bodies, PINs, or unnecessary phone/financial details.

## Phase 5 — Connect the Android app and sync

- Add Android sign-in and secure token storage only after the web/admin/auth prototype passes.
- Implement Room outbox, stable IDs, account cursor, tombstones, retries, and offline queue before enabling cloud sync.
- Sync only approved customer and transaction/payment records. Keep PINs, raw SMS bodies, and per-device SIM subscription assignments local.
- Account switch must isolate local data; same-account sign-out preserves local data; switching to another account warns about unsynced changes and clears the prior account's local dataset after confirmation.
- Add two-phone enrollment and per-device SIM setup from the linked multi-phone plan.
- Realtime wakes a client to pull; periodic/manual cursor sync recovers missed notifications. Normal sync never triggers USSD.

## Phase 6 — Later operator website

- Add a separate operator portal only after app account creation and sync are reliable.
- Operator can view their own customers, transactions, failed attempts, and sync/device status through the same account-scoped API.
- Add customer editing with defined conflict resolution and auditable changes.
- Treat website recharge as a separate future phase: durable request targeted to one authorized device, expiry/idempotency, phone-side validation, local confirmation, and outcome reporting. It cannot directly execute USSD.

## Acceptance criteria before launch

- First admin can only be created through private bootstrap, and bootstrap is unusable after setup.
- Admin can create an operator; operator receives a one-time email link, sets their own password, and logs in by username.
- Password recovery by username sends only to the verified email and does not disclose whether an account exists.
- Normal operator cannot access admin UI or endpoints. Admin routes and writes are protected server-side.
- No browser or Android artifact contains a database credential or privileged secret.
- Two-phone limit, device list, revoke, and slot reuse work under simultaneous registration attempts.
- Cross-account isolation, offline Android operation, account switch data cleanup, and pending outbox confirmation pass tests with synthetic data.
- Restore, monitoring, email delivery, deployment rollback, and security incident procedures are documented.

## Related plans

- [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md)
- [Multi-phone setup and SIM roles](../06-accounts/01_MULTI_PHONE_SIM_SETUP.md)
- [Database plan](../08-data-backend/00_DATABASE_PLAN.md)
- [Neon/PostgreSQL sync](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md)
- [Multi-device sync](../09-sync/00_MULTI_DEVICE_FAST_SYNC.md)
- [Remote management website](00_REMOTE_MANAGEMENT_WEBSITE.md)
