# Admin dashboard and account management

Status: **admin website and account APIs implemented; production deployed and first admin bootstrapped; Preview/device verification pending**

## Purpose

Deploy the private administrator site in `admin-web/` on Vercel. The admin creates operator accounts, sets their initial passwords, and manages access. It is not the operator-facing customer website.

## Authentication and password rules

- Neon Managed Better Auth authenticates sessions and stores the credential/password hash in its own Neon Auth tables.
- Login accepts username or email; the server resolves a username to the account email.
- Do not require email verification or send emails for setup, verification, or resets.
- The owner creates the first admin using the private bootstrap script and an owner-chosen initial password.
- The admin enters an initial password when creating an operator. The operator must change it at first sign-in before device enrollment or account APIs are enabled.
- Forgotten passwords are handled by an admin setting a new initial password and re-enabling the forced-change flag.
- Never persist, log, return, or store a password/hash in app-owned tables. Initial passwords are submitted over HTTPS and held only transiently in the form/request.
- Keep Better Auth public sign-up disabled. Only the private bootstrap script may create the first admin; normal account creation requires an authenticated admin session.
- Bound the server-side Better Auth `admin/create-user` call with a timeout, return clear non-secret errors, and remove the Better Auth user if the app account/member insert fails. Never leave the browser request loading indefinitely.

## Admin capabilities

- Sign in/out and force the first password change.
- View account counts, status, and active devices.
- Create operator accounts with username, contact email, display name, and confirmed initial password.
- List an operator's registered devices and revoke one when it is lost or retired; never expose SIM subscription IDs.
- Enforce unique usernames/emails, 10-character minimum initial/new password, server-side authorization, CSRF/origin checks, and rate limits.
- Show whether the operator still needs to change the initial password.
- Do not expose database credentials, auth cookies, or passwords to browser code or logs.

## Deployment state

- Vercel project: `sales-qardho/admin-web`.
- Git repository: `imabdram/casri-data-amtel`; root directory `admin-web/`; production branch `main`.
- Production is deployed at `https://admin-web-two-flax.vercel.app` with production Neon settings, migrations `0001`–`0003` applied, and the first administrator bootstrapped. Preview uses the Neon development branch.
- No email provider is needed under the selected password policy.

## Remaining work

1. ~~Apply reviewed schema migrations to Production and set production-only environment variables in Vercel.~~ Done 2026-12-16.
2. ~~Run the private first-admin bootstrap with a hidden local password prompt.~~ Done 2026-12-16.
3. Verify operator creation (timeout/error handling), forced password change, and admin authorization on Preview before deploying the fix to Production.
4. Verify Android customer sync, latest-edit-wins conflicts, device revocation, and WorkManager background sync on real devices before calling the online system production-ready.
