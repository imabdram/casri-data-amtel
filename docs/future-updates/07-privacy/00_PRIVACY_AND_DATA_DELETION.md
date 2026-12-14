# Privacy, retention, and data deletion

Status: **Future planning — no cloud data collection or deletion flow is implemented**

## Goal

Give users a clear understanding and control of the information stored locally and, if future synchronization is approved, on the server.

## Data handling principles

- Collect and synchronize only the fields needed for an explicitly described feature.
- Do not synchronize PINs, authentication secrets, or raw SMS text by default.
- Keep local app operation available when offline.
- Scope all server records to the authenticated account and prevent cross-account access.
- Explain data collection, storage location, purpose, and retention before enabling sync.
- Protect data in transit and at rest, with access limited to the services that need it.

## Decisions required before cloud sync

- Inventory every proposed field and document its purpose and sensitivity.
- Set retention periods for account records, transaction history, diagnostic events, and backups.
- Define how users export their data and request deletion.
- Define whether deletion is immediate or delayed by backups, and document the final removal timeline.
- Decide how account deletion affects devices that are offline and how queued local changes are handled.
- Define support access, audit logging, incident response, and backup restoration safeguards.
- Review applicable privacy obligations for the locations where the app is distributed and used.

## User controls to plan

- Clear explanation and explicit opt-in before first synchronization.
- A way to pause synchronization and see its current status.
- Data export in a documented, portable format.
- Account and cloud-data deletion request with a clear confirmation and completion status.
- A way to sign out and remove account credentials from the device without accidentally deleting local records.

## Verification requirements

- Test that one account cannot read, change, or delete another account's records.
- Test export and deletion with simulated data, including offline devices and pending sync work.
- Verify deletion behavior across primary storage and backups according to the published retention policy.
- Confirm logs and diagnostics do not expose SMS contents, PINs, tokens, phone numbers, or financial details unnecessarily.

Approve this policy alongside [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md) and [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md) before building cloud features.
