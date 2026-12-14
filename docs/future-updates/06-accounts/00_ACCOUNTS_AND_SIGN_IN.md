# Accounts and sign-in

Status: **Future planning — no account or sign-in feature is implemented**

## Goal

Let each person or operator access their own app data from an authenticated account, including after changing phones. Account identity will provide the ownership boundary for future Neon/PostgreSQL synchronization.

## Recommended login option

Use **one verified email address and password** for both the Android app and management website, backed by a managed identity/authentication service. Users create one account and use the same credentials in both places. The provider handles password verification, email confirmation, password reset, session issuance, and revocation; Neon stores the provider's stable user ID and account membership, never the password.

- Require email verification before enabling cloud data access.
- Provide a password reset flow through the verified email address; never ask support staff to retrieve or set a user's password.
- Allow long unique passphrases and password managers; rate-limit repeated login/reset attempts.
- Offer MFA for account owners/admins, preferably required before enabling remote recharge controls.
- Keep core local app functions available when signed out or offline.
- Use short-lived access tokens and revocable refresh sessions. Store Android refresh credentials in Android secure storage; use secure, HTTP-only, same-site cookies for the website where supported.
- Require re-authentication for sensitive actions such as changing recovery credentials, revoking devices, or changing remote-recharge permissions.

This is the recommended starting choice, not a provider selection. Select the identity vendor after comparing Android SDK support, web integration, account recovery, MFA, cost, and data-region needs. Do not implement custom password storage as part of the first version. If a custom auth service is ever chosen, follow modern salted password-hashing guidance such as Argon2id and obtain a security review. [OWASP Password Storage guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)

## Decisions still required before implementation

- Decide whether accounts belong to an individual, a business/operator, or both.
- Choose the managed identity provider and whether email/password is sufficient for the first release.
- Define account recovery when a user loses access to their email or device.
- Decide whether one account can be used on multiple devices and how devices are revoked.
- Specify what happens to local data when signing out or switching accounts.
- Define whether account creation and synchronization are optional; core local app use should remain available without an account unless product requirements are explicitly changed.

## Security requirements

- The Android app must never contain database credentials or privileged server keys.
- The app and website must authenticate against the same identity provider and backend account mapping.
- The backend must verify identity and enforce account ownership on every read and write.
- Tokens must be stored using Android's secure storage facilities, refreshed safely, and revocable.
- A signed-in account must never expose another account's customers, transactions, or settings.
- Authentication and ordinary data sync must not trigger or approve USSD actions. Only a command submitted through the authenticated project website/backend may request a recharge, and the phone must independently validate it and require local confirmation as described in [Remote management website](../10-website/00_REMOTE_MANAGEMENT_WEBSITE.md).

## Implementation outline for a later version

1. Approve the individual/business account model, select the identity provider, and confirm recovery/MFA/device rules.
2. Define API authorization and account-isolation tests before connecting app screens.
3. Add sign-in, sign-out, session expiry, and recovery flows with clear error handling.
4. Add account switching behavior that prevents data from one account appearing in another account's local view.
5. Test token expiry, revoked devices, offline use, account switching, and isolation using simulated accounts and data.

Coordinate this plan with [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md) and [Privacy, retention, and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md) before implementation.
