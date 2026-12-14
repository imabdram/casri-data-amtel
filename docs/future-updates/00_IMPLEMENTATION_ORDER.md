# Future work — implementation order

This is the compact roadmap for humans and coding agents. Implement only the current item. Each task should have its own scope, tests, and completion record before moving on.

For the detailed dependency sequence for account sign-in, Neon sync, and the website, use [00_ONLINE_SYNC_WEBSITE_ORDER.md](00_ONLINE_SYNC_WEBSITE_ORDER.md). That file is the focused index for phases 6–11 below.

## How to use this roadmap

Give the coding agent:

1. The exact numbered task below.
2. Only the linked plan file(s) for that task.
3. The relevant source files named in those plans, if needed.

Do not ask it to read every future plan or implement multiple roadmap items in one pass. Read `TASKS.md` first; read `DECISIONS.md` when changing architecture, database, or USSD behavior. Stop and report if the task requires changing a decision.

## Ordered work

| Order | Work item | Read these plans | Depends on |
|---:|---|---|---|
| 1 | Reproduce and fix confirmed current bugs; prioritize data/recharge safety | [Bug fixing](01-bug-fixing/00_BUG_FIXING_PLAN.md) | Current `TASKS.md` and latest test report |
| 2 | Improve measured startup, screen response, lists, and search | [Performance](02-performance/00_APP_PERFORMANCE_PLAN.md) | Baseline measurements; may proceed alongside item 1 only as a separate task |
| 3 | Harden release verification, signing-key recovery, and incident response | [Release testing](03-release-operations/00_RELEASE_TESTING_AND_ROLLBACK.md), [GitHub releases](03-release-operations/01_GITHUB_RELEASES.md) | Version/build/upload automation is implemented; release key and GitHub access configured |
| 4 | Improve restore safety and backup coverage | [Backup and recovery](04-backup-recovery/00_BACKUP_AND_RECOVERY.md) | Local JSON export/import already exists; review current format and Room schema |
| 5 | Design VIP pricing and who may change it | [VIP discounts](05-vip-pricing/00_VIP_BUNDLE_DISCOUNTS.md), [Discount administration](05-vip-pricing/01_VIP_DISCOUNT_ADMINISTRATION.md) | Pricing, authorization, and accounting rules decided |
| 6 | Decide account ownership, shared email/password sign-in, recovery, and device access | [Accounts](06-accounts/00_ACCOUNTS_AND_SIGN_IN.md) | Select one managed identity provider for app and website |
| 7 | Approve privacy, retention, export, and deletion rules | [Privacy/data deletion](07-privacy/00_PRIVACY_AND_DATA_DELETION.md) | Account/data inventory |
| 8 | Finalize shared data model, API contract, and Neon schema | [Database plan](08-data-backend/00_DATABASE_PLAN.md), [Neon sync](08-data-backend/01_NEON_POSTGRESQL_SYNC.md) | Items 6–7; schema/API review |
| 9 | Prepare Room for reliable offline sync and multi-device conflict handling | [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md), [Database plan](08-data-backend/00_DATABASE_PLAN.md) | Item 8; explicit Room migrations |
| 10 | Build website read-only views, then customer management and live status | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Fast sync](09-sync/00_MULTI_DEVICE_FAST_SYNC.md) | Items 6–9; authenticated backend |
| 11 | Add website-only recharge requests and phone acknowledgement | [Remote website](10-website/00_REMOTE_MANAGEMENT_WEBSITE.md), [Database plan](08-data-backend/00_DATABASE_PLAN.md) | Item 10; local confirmation and command safeguards |

Items 1–5 concern the current/local app and can be scheduled independently when their prerequisites are met. Items 6–11 form the online account/database/website dependency chain; do not start them out of order.

## Small-task rule

Break each item into reviewable changes. A good task changes one bounded behavior, updates its relevant docs, and defines targeted verification. Avoid broad prompts such as “implement the whole roadmap.” Update `TASKS.md` after completed work. The detailed plan remains the source of acceptance criteria for its item; this file only sets order and context boundaries.
