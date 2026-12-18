# Accounts and sign-in

Status (refreshed 2026-12-17): **account login, admin/operator creation, device registration/revocation, and customer sync implemented; production operator rollout verification and further hardening remain pending**

## Current account/password policy

- Neon Managed Better Auth authenticates username-resolved email plus password. Username lookup occurs only in the protected server API.
- Do not require email verification and do not send setup, verification, or password-reset emails.
- The first administrator chooses an initial password during private bootstrap. Admins set an initial password when creating an operator.
- An account created with an initial password is marked `password_change_required`. The first successful sign-in must show a change-password page before the user can access management or mobile APIs.
- Password changes require the current password and a different new password of at least 10 characters. Better Auth applies its password hashing and stores the credential in `neon_auth`; the app schema must never store a password or password hash.
- Public registration remains disabled. Operator creation is admin-only. If a user forgets a password, the admin privately sets a new initial password and the user is forced to change it again.
- Email remains an account contact/login alias only; its ownership is not verified.

## Current implementation

- `admin-web/` supports username-or-email admin sign-in, creates operators with an admin-entered initial password, and enforces first-sign-in password changes.
- Android supports username-or-email sign-in, securely stores the session, and requires the operator to change an initial password before enrolling the device.
- The admin website can list an operator's registered devices and revoke one; revoked devices show Needs attention in the app and require sign-in again. SIM subscription IDs are never exposed.
- Schema migration `0003_password_change_required.sql` adds force-change flags to admin and operator mappings. Password hashes remain in Better Auth's Neon Auth tables.
- Neon development email/password auth has email verification disabled and public sign-up disabled. First-admin bootstrap privately enables sign-up only while creating the first identity, disables it immediately, assigns the admin role, and sets the force-change flag.
- The online Preview is protected by Vercel login and uses the Neon development branch. Production `admin-web` is deployed (https://admin-web-two-flax.vercel.app) and production auth/admin bootstrap have been configured; verify production DB migration/rollout status before relying on sync in production.

## Account ownership and devices

- One account belongs to one operator. An operator may enroll any number of phones; each registered device is listed in the Account screen and the admin website so stale ones can be removed.
- A phone selects its own Amtel sending SIM and payment SMS receiving SIM. SIM subscription IDs stay local and are not synchronized.
- Local Room, SMS processing, and USSD continue to work when signed out or offline.
- Signing out does not delete local data. Account switching and pending sync data require explicit handling before sync is enabled.
- Password-change-required users cannot register devices, read account data, or sync until the password change succeeds.

## Security and recovery

- Keep database URLs and service credentials server-side in Neon/Vercel environment settings. Never put them in Android resources, public build variables, docs, or Git.
- Keep password fields transient in the UI/request; never log, persist, or return the initial password. The admin must deliver it to the operator privately.
- Rate-limit sign-in attempts, use generic credential errors, require HTTPS, protect cookie-authenticated routes against cross-origin requests, and audit admin password resets without recording the password.
- Lost-password recovery is an admin action: set a new initial password, leave `password_change_required=true`, and tell the account owner through a channel they already control. No email service is part of this flow.
- Add MFA and session/device management as later hardening work; do not claim these are currently implemented.

## Remaining work

1. Verify Android customer sync, latest-edit-wins conflicts, device revocation, and WorkManager background sync on real devices.
2. Verify production schema migration, environment configuration, and sync rollout before enabling full production sync operations.
3. Create the first admin using the private bootstrap script and a locally entered initial password.
4. Verify on Preview that admin/operator first-login changes gate all privileged endpoints, then build the Android release with the deployed API URL.
5. Admin-managed password reset and session revocation are implemented (`POST /api/admin/operators/{operatorId}/password`); audit history remains before broader rollout.
