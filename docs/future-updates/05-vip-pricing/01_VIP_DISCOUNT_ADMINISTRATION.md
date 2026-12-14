# VIP discount administration

Status: **Future planning — discount controls are not implemented**

## Goal

Make it clear who can create, change, assign, and disable VIP discounts, and make every pricing change reviewable.

## Planned controls

- Define roles such as owner/admin and operator, including which roles may change prices.
- Require confirmation when creating or editing a discount, showing the standard price, discounted payment amount, bundle, affected customers, and validity period.
- Keep an audit history with actor, time, previous value, new value, and reason; do not expose secrets in the audit record.
- Show active/expired/disabled state and allow an authorized user to disable a rule quickly.
- Warn about overlapping rules, invalid amounts, and rules that could match unintended customers.
- If accounts and sync are introduced, enforce permissions on the server as well as in the UI and record which account made the change.

## Verification

- Test role restrictions and account separation with simulated accounts.
- Test that unauthorized users cannot change discounts through either the UI or API.
- Test audit history, disable behavior, overlapping rules, and preservation of transaction pricing facts.
- Ensure discount edits never automatically initiate a recharge.

Coordinate this with [VIP bundle discounts](00_VIP_BUNDLE_DISCOUNTS.md), [Accounts and sign-in](../06-accounts/00_ACCOUNTS_AND_SIGN_IN.md), and [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md).
