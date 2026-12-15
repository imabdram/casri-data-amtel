# Privacy, retention, and data deletion

Status: **Development customer sync is implemented; local privacy/retention decisions are agreed; full cloud deletion/export policy remains future work**

## Open questions before cloud sync

1. Approve a field-by-field allowlist for customers, transactions, payment facts, unknown payments, and external recharge confirmations.
2. Set retention periods for active records, audit events, tombstones, backups, and deleted-account data.
3. Decide the account export format, delivery method, and whether export includes transaction history.
4. Define account deletion completion: backup expiry, legal/operational retention exceptions, and how offline phones learn the account was deleted or revoked.
5. Decide encryption requirements for sensitive customer/payment fields at rest and in backups, plus key ownership/rotation.
6. Set log/telemetry retention and which metadata is allowed; prohibit passwords, tokens, raw SMS, PINs, and unnecessary phone/payment details.
7. Define data-region and jurisdiction review for the planned Frankfurt hosting region and the operator's customer/payment data.

Settled choices: no PINs or raw SMS bodies in cloud sync; physical SIM subscription IDs remain local, with only role-level device capability shared; Room remains usable offline. Locally, the Amtel PIN is encrypted at rest and raw SMS bodies in transactions/unknown payments are cleared after 30 days while the payment/transaction facts remain.

## Settled local retention and protection (2026-12-15)

- Do not display a raw PIN in transaction details or notifications; mask stored USSD codes for display and encrypt the PIN at rest.
- Automatically clear raw SMS bodies older than 30 days from `transactions` and `unknown_payments`; keep the transaction/payment record and structured facts. Cleanup runs at app start and periodically every 24 hours through WorkManager, independent of network, sync, and USSD work.
- Keep PINs, raw SMS, physical SIM subscription IDs, and auth secrets out of the sync payload and audit logs.
- Customer tombstones and server retention periods still need a final purge policy before production rollout.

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
