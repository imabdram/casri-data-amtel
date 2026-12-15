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

The schema includes isolated operator accounts, case-insensitive username/email mappings, a two-active-device limit, device role readiness, an idempotent sync event feed, device cursors, and login throttling. The initial sync endpoint accepts customer records only and enforces a strict field allowlist; it rejects raw SMS, PINs, and physical SIM subscription IDs.

## First administrator

On Windows, run the bootstrap script with a process-only execution policy override if PowerShell blocks unsigned scripts:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force
.\dev-tools\scripts\bootstrap-neon-admin.ps1
```

This override ends when the PowerShell window closes; it does not change the saved machine or user policy. The script prompts locally for the owner-chosen initial password without echoing it, creates the Better Auth identity, disables public sign-up, grants the admin role, and sets `password_change_required`. The admin must change that initial password on first sign-in. Admin-created operators also receive an admin-set initial password and must change it before their account can access APIs or register a phone. Better Auth hashes/stores credentials in Neon Auth; app-owned tables store only the change-required flag. Email verification and password setup/reset emails are disabled.

## Vercel deployment

Set the server environment variables in Vercel: `DATABASE_URL`, `NEON_AUTH_BASE_URL`, `AUTH_RATE_LIMIT_SECRET`, and optionally `ADMIN_SESSION_COOKIE`. Use the production Neon endpoint only in Vercel Production; use development values in Preview. Keep credentials out of `NEXT_PUBLIC_*` variables. The Vercel project is already linked to GitHub and a protected Preview is deployed.

The app currently exposes `/api/health`, admin login/operator management routes, mobile sign-in/device registration, and customer-event sync. Operators and the Android app remain local/offline-first when the server is unavailable.
