# Accounts and sign-in

Status: **Future planning — no account or sign-in feature is implemented**

## Goal

Let each person or operator access their own app data from an authenticated account, including after changing phones. Account identity will provide the ownership boundary for future Neon/PostgreSQL synchronization.

## Decisions required before implementation

- Decide whether accounts belong to an individual, a business/operator, or both.
- Choose the sign-in method, such as email link, password, or a trusted identity provider.
- Define account recovery and what happens when a user loses access to their email or device.
- Decide whether one account can be used on multiple devices and how devices are revoked.
- Specify what happens to local data when signing out or switching accounts.
- Define whether account creation and synchronization are optional; core local app use should remain available without an account unless product requirements are explicitly changed.

## Security requirements

- The Android app must never contain database credentials or privileged server keys.
- The backend must verify identity and enforce account ownership on every read and write.
- Tokens must be stored using Android's secure storage facilities, refreshed safely, and revocable.
- A signed-in account must never expose another account's customers, transactions, or settings.
- Authentication and ordinary data sync must not trigger or approve USSD actions. Only a command submitted through the authenticated project website/backend may request a recharge, and the phone must independently validate it and require local confirmation as described in [Remote management website](REMOTE_MANAGEMENT_WEBSITE.md).

## Implementation outline for a later version

1. Approve the account model, sign-in method, recovery, and multi-device rules.
2. Define API authorization and account-isolation tests before connecting app screens.
3. Add sign-in, sign-out, session expiry, and recovery flows with clear error handling.
4. Add account switching behavior that prevents data from one account appearing in another account's local view.
5. Test token expiry, revoked devices, offline use, account switching, and isolation using simulated accounts and data.

Coordinate this plan with [Neon/PostgreSQL synchronization](NEON_POSTGRESQL_SYNC.md) and [Privacy, retention, and data deletion](PRIVACY_AND_DATA_DELETION.md) before implementation.
