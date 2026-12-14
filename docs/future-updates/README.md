# Future updates

This folder contains planning notes for features that are intentionally not part of the current release. The core app workflow must continue to work 100% offline. Internet is needed only for optional online features, including manually checking GitHub updates and future data synchronization.

The first planned area is optional synchronization with a Neon-hosted PostgreSQL database. It is planning only: the Android app currently remains offline-first, with Room as its local source of truth.

## Planned work

- [Neon/PostgreSQL synchronization](NEON_POSTGRESQL_SYNC.md)
- [Database schema and rollout plan](DATABASE_PLAN.md)
- [GitHub Releases and update distribution](GITHUB_RELEASES.md)
- [Accounts and sign-in](ACCOUNTS_AND_SIGN_IN.md)
- [Privacy, retention, and data deletion](PRIVACY_AND_DATA_DELETION.md)
- [VIP bundle discounts](VIP_BUNDLE_DISCOUNTS.md)
- [Multi-device sync and fast synchronization](MULTI_DEVICE_FAST_SYNC.md)
- [Data backup and recovery](BACKUP_AND_RECOVERY.md)
- [Release testing and rollback](RELEASE_TESTING_AND_ROLLBACK.md)
- [VIP discount administration](VIP_DISCOUNT_ADMINISTRATION.md)
- [Remote management website](REMOTE_MANAGEMENT_WEBSITE.md)
- [App speed and interface responsiveness](APP_PERFORMANCE_PLAN.md)
- [App bug-fixing and reliability](BUG_FIXING_PLAN.md)

## Not being changed now

- No network client or backend service is being added.
- No Neon credentials, API keys, or database connection details belong in the Android app.
- SMS parsing, customer matching, backups, and USSD execution remain local.
- Ordinary data sync never triggers USSD. Future recharge requests may be accepted only through the authenticated project website/backend command path and must pass the safeguards in the website plan; other sources are rejected.

When this work is eventually started, update `DECISIONS.md`, `DATABASE.md`, `REQUIREMENTS.md`, and `TASKS.md` as the design becomes approved and implementation begins.
