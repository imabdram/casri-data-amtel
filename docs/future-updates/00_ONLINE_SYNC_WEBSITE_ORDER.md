# Online database, admin website, and Android features

This is the current ordered plan and status. It supersedes older email-based onboarding notes in archived feature plans.

## Accepted identity and password policy

- Neon Managed Better Auth handles password sign-in, password hashing, and stored credentials in Neon Auth tables.
- Users enter either username or email. The server resolves usernames to email before calling Better Auth.
- Email verification and email setup/reset messages are disabled; no SMTP account is needed.
- A private first-admin bootstrap sets an initial password. The admin sets an initial password when creating each operator. The first successful sign-in must change it before privileged APIs or device enrollment are allowed.
- Passwords are not stored or hashed in app-owned tables. `password_change_required` is only an enforcement flag.
- Public sign-up stays disabled. Account recovery is an admin reset to a new initial password, followed by another forced change.

## Current status

| Area | Status |
|---|---|
| Neon development branch | Managed Better Auth enabled; migrations `0001`, `0002`, and `0003` applied. Production branch remains unchanged. |
| Admin website | Protected Next.js app and APIs implemented; local production build passes. |
| Vercel/GitHub | `admin-web` project connected to `imabdram/casri-data-amtel`, root `admin-web/`, branch `main`. |
| Vercel Preview | Ready at `https://admin-nohx1tduz-sales-qardho.vercel.app`; development Neon environment; health endpoint returned `ok`; Preview is protected by Vercel login. |
| Android | Login, encrypted session, device enrollment/readiness status, and offline-first customer outbox/pull sync implemented. Room remains authoritative; sync is customer-only and never triggers USSD. |
| Production | Not migrated, configured, or deployed. No admin identity has been bootstrapped. |

## Ordered remaining work

1. **Production database:** review and apply app migrations to the production Neon branch; configure production `DATABASE_URL`, matching Managed Better Auth URL, and rate-limit secret in Vercel Production. Keep Preview on development values.
2. **Private first-admin bootstrap:** on Windows, follow the two-command PowerShell example in `admin-web/README.md` if the unsigned script is blocked. The execution-policy override is process-only and does not change the saved policy. The script prompts for the owner-chosen initial password without echoing it. Sign in through the protected website and change it immediately.
3. **Android password flow:** verify users with `password_change_required` cannot access devices or sync until they change their initial password. Build Android with the deployed API URL.
4. **Offline-first customer sync:** implemented with stable customer IDs, Room outbox, explicit Room migration, upload acknowledgement, pull/cursor handling, and pending/error status. Never sync PINs, raw SMS, or SIM subscription IDs.
5. **Rollout:** verify two-device isolation and idempotent sync, then deploy production gradually. Ordinary sync must never initiate USSD.

## Fixed system boundaries

- Android Room, SMS processing, and local USSD/recharge continue to work offline.
- Android and browser clients call the protected server API; neither receives database credentials.
- Sync is account-scoped and resumable. It does not send recharges or carry raw SMS/PIN data.
- Initial scope is admin account creation and customer sync. Operator-facing website controls and remote recharge are later phases.
