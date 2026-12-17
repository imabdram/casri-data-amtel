# Online database, admin website, and Android features

This is the current ordered plan and status. It supersedes older email-based onboarding notes in archived feature plans.

## Accepted identity and password policy

- Neon Managed Better Auth handles password sign-in, password hashing, and stored credentials in Neon Auth tables.
- Users enter either username or email. The server resolves usernames to email before calling Better Auth.
- Email verification and email setup/reset messages are disabled; no SMTP account is needed.
- A private first-admin bootstrap sets an initial password. The admin sets an initial password when creating each operator. The first successful sign-in must change it before privileged APIs or device enrollment are allowed.
- Passwords are not stored or hashed in app-owned tables. `password_change_required` is only an enforcement flag.
- Public sign-up stays disabled. Account recovery is an admin reset to a new initial password, followed by another forced change.

## Current status (refreshed 2026-12-17)

| Area | Status |
|---|---|
| Neon development branch | Managed Better Auth enabled; migrations `0001`, `0002`, and `0003` applied. |
| Admin website | Protected Next.js app and APIs implemented; local production build passes. |
| Vercel/GitHub | `admin-web` project connected to `imabdram/casri-data-amtel`, root `admin-web/`, branch `main`. |
| Vercel Preview | Latest Preview uses the development Neon environment; health endpoint returned `ok`; Preview is protected by Vercel login. Use the latest deployment URL. |
| Android | Login, encrypted session, device enrollment/revocation, readiness status, explicit Amtel-unavailable role, customer outbox/pull sync, WorkManager background sync, PIN privacy, raw-SMS cleanup, atomic duplicate protection, and permission onboarding are implemented. Room remains authoritative; sync is customer-only and never triggers USSD. Cross-device, WorkManager, and physical-device verification remain pending. |
| Production | Production Neon migrations, Vercel environment, administrator bootstrap, and the admin website deployment are recorded as complete in `TASKS.md` and `docs/WEBSITE_DEPLOYMENT.md`. Production operator creation and mobile rollout verification remain pending. |

## Ordered remaining work

1. **Preview and production verification:** verify operator creation, forced first sign-in, password change, device registration, and safe error/timeout behavior with designated test accounts before creating a real operator.
2. **Cross-device verification:** test latest-edit-wins conflicts, account isolation, tombstones, WorkManager retry/recovery, device revocation, backups, and offline/reconnect behavior on authorized test devices.
3. **Physical safety verification:** validate USSD timeout/recovery, foreground-service startup, SIM gating, and permission recovery on supported Android devices. Never use a real recharge during automated testing.
4. **Rollout:** proceed only after the Preview, production-build, and authorized device checks pass. Ordinary sync must never initiate USSD.

## Fixed system boundaries

- Android Room, SMS processing, and local USSD/recharge continue to work offline.
- Android and browser clients call the protected server API; neither receives database credentials.
- Sync is account-scoped and resumable. It does not send recharges or carry raw SMS/PIN data.
- Initial scope is admin account creation and customer sync. Operator-facing website controls and remote recharge are later phases.
