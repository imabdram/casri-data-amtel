# casri data amtel admin website

This Next.js app is the protected operator administration site and server API. It uses Neon Managed Better Auth for passwords and sessions; `app.admin_users` and `app.account_members` hold server-only username/email mappings. A username is resolved to its stored email only inside the server login route. No password or database credential is stored in the app tables.

## Local configuration

Copy `.env.example` to `.env.local` and configure:

- `DATABASE_URL`: Neon development branch connection string. Server only.
- `NEON_AUTH_BASE_URL`: Managed Better Auth endpoint for the same branch.
- `AUTH_RATE_LIMIT_SECRET`: random secret used to fingerprint login identifiers and IPs for rate limits.

Never commit `.env.local`. Keep local work on the Neon development branch. The production branch is not a development target.

## Database

SQL migrations live in `../database/migrations/` and are applied in order:

```powershell
npm run db:migrate
```

The schema includes isolated operator accounts, case-insensitive username/email mappings, unlimited active device registration with device revocation, device role readiness, an idempotent sync event feed, and login throttling. The initial sync endpoint accepts customer records only and enforces a strict field allowlist; it rejects raw SMS, PINs, and physical SIM subscription IDs.

## First administrator

On Windows, run the bootstrap script with a process-only execution policy override if PowerShell blocks unsigned scripts:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force
# Production first administrator:
.\dev-tools\scripts\bootstrap-neon-admin.ps1 -Branch production -AdminOrigin "https://admin-web-two-flax.vercel.app"
```

This override ends when the PowerShell window closes; it does not change the saved machine or user policy. The script defaults to the development branch; always pass the intended branch and the matching trusted origin (`AdminOrigin` is required and old Preview URLs are not used). It prompts locally for the owner-chosen initial password without echoing it, creates the Better Auth identity, disables public sign-up, grants the admin role, and sets `password_change_required`. The admin must change that initial password on first sign-in. Admin-created operators also receive an admin-set initial password and must change it before their account can access APIs or register a phone. Better Auth hashes/stores credentials in Neon Auth; app-owned tables store only the change-required flag. Email verification and password setup/reset emails are disabled.

## Operator creation

Creating an operator calls the branch's Better Auth admin endpoint (`admin/create-user`) with a 15-second timeout. The route validates username, email, and initial password, creates the Better Auth identity (letting Better Auth apply its default `user` role so a separate `set-role` permission is not required), then inserts `app.accounts` and `app.account_members` in one database transaction with `password_change_required = true`. If the database step fails, the Better Auth user is removed. If an upstream duplicate email has no matching admin/operator row (an orphan from an earlier partial or timed-out creation), the route removes that orphan and retries once. Failures return 502 (upstream rejected the request — including an untrusted site origin or missing admin role), 504 (upstream timed out), 409 (username or email collision), or 503 (other provisioning failure). Server logs contain only HTTP status codes and error names — never cookies, tokens, passwords, emails, or connection strings. The browser request also has a 25-second timeout so a stalled request cannot leave the UI in "Creating…".

`admin/create-user` is cookie-authenticated, so the deployed site's origin must be registered as a trusted Neon Auth domain on the same branch (see the bootstrap script below). Mobile sign-in and device registration do not forward admin cookies and are not blocked by that origin allowlist. Managed-auth 403/429/5xx and origin rejections during sign-in or password change now return `auth_unavailable` (503) instead of a false "wrong username/email or password" 401, and do not consume the failed-login budget.

## Operator password recovery

Administrators can reset an existing operator's password from the operator table (**Reset password**). The admin enters and confirms a new initial password (10–128 characters, the same limits as operator creation), reviews a confirmation that the operator's current password will stop working, and submits. The server validates the input again.

The reset route is `POST /api/admin/operators/{operatorId}/password`, admin-only and same-origin protected. It looks the target up in `app.account_members` and refuses admin or unrelated auth users. Because Better Auth and the app database cannot share a transaction, the route sets `password_change_required = true` first, calls Better Auth `admin/set-user-password`, then attempts `admin/revoke-user-sessions`. If the provider rejects or times out, the previous flag value is restored (best effort). A revoke failure does not fail the reset: the forced-change flag still blocks privileged APIs. Errors are generic and logs contain only status codes and error names.

The operator signs in with the new initial password, is shown the change-password screen, and cannot sync, register a device, or call privileged APIs until the change succeeds. The admin must deliver the initial password privately (for example in person or through an already-trusted private channel); no email is sent. Session revocation is best effort: if Better Auth rejects it, old sessions remain authenticated but are blocked from privileged APIs by the server-side flag, except the change-password route.

## Mobile device management

The Android Account screen uses three authenticated mobile routes:

- `POST /api/mobile/devices` registers or refreshes this installation. All active devices for the account are returned by the device-list endpoint; devices can be revoked from another registered phone or the admin website.
- `GET /api/mobile/devices` lists all of the account's active devices (ID, display name, app version, role flags, last-seen and created times). There is no device-count limit. It never returns installation IDs, SIM subscription IDs, phone numbers, or auth secrets.
- `DELETE /api/mobile/devices` removes another device from the account. The request must include the current device ID and the target device ID; the server verifies both belong to the authenticated account, refuses self-removal, and leaves the target's local app data and SIM configuration untouched. Removal is idempotent. A removed phone cannot register itself again from the app; an administrator must re-authorize it (`PATCH /api/admin/operators/{operatorId}/devices`) before signing in works there again.

Removal is authenticated by the operator's bearer session and confirmed in the app. There is no mobile password step-up endpoint, so the server cannot require a second password entry for this action.

## Vercel deployment

Set the server environment variables in Vercel: `DATABASE_URL`, `NEON_AUTH_BASE_URL`, `AUTH_RATE_LIMIT_SECRET`, and optionally `ADMIN_SESSION_COOKIE`. `DATABASE_URL` and `NEON_AUTH_BASE_URL` must point to the **same Neon branch**; a production database with a development auth endpoint (or vice versa) makes sign-in fail with a false wrong-credentials error because the operator's `auth_user_id` will not match the Better Auth user. Use the production Neon endpoint only in Vercel Production; use development values in Preview. Keep credentials out of `NEXT_PUBLIC_*` variables. The Vercel project is already linked to GitHub and a protected Preview is deployed.

To check the production configuration without exposing secrets, run `neon neon-auth status --project-id <id> --branch production`, `neon neon-auth domain list --project-id <id> --branch production`, and `neon neon-auth plugins get admin --project-id <id> --branch production`. Confirm the site origin is trusted and the admin plugin is enabled; if the admin session lacks the admin role, grant it again with `neon neon-auth user set-role <admin-user-id> --roles admin --project-id <id> --branch production`.

The app currently exposes `/api/health`, admin login/operator management routes, mobile sign-in/device registration/device management, and customer-event sync. Operators and the Android app remain local/offline-first when the server is unavailable.
