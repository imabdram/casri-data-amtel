# Accounts and sign-in

Status: **Future planning — no account or sign-in feature is implemented**

## Open questions before implementation

1. Better Auth prototype result and final choice: Neon-managed Better Auth or self-managed Better Auth.
2. Initial admin MFA and emergency recovery/lockout procedure.
3. Exact invitation expiry, resend limits, and behavior before an operator verifies email and sets a password.
4. Whether operator accounts require MFA; decide separately from the admin requirement.
5. Lost recovery-email process and how support verifies account ownership without disclosing credentials.
6. Session/token lifetime and how quickly device revocation must take effect while a phone is offline.
7. Existing local-only app data migration and account-switch handling for pending outbox records.

Settled choices: username/password login; verified email for recovery; private one-time backend bootstrap for the first admin; admin-created operator accounts with no public registration; one operator per account; maximum two authorized phones; same-account sign-out keeps local data; switching accounts warns about pending changes and clears the prior account's dataset only after confirmation.

## Goal

Let each person or operator access their own app data from an authenticated account, including after changing phones. Account identity will provide the ownership boundary for future Neon/PostgreSQL synchronization.

## Account ownership model

- One account belongs to one operator.
- The operator may sign in on multiple authorized phones; those phones synchronize the same account data.
- This phase does not support multiple operators sharing one account or team roles.
- Limit each operator account to two authorized phones at a time. Show the registered phones in **Settings → Devices**, with device name/model, last-seen time, and a **Remove device** action. Removing a device revokes its server access and frees a slot for another phone.
- Signing out of an account keeps that account's local data on the phone so it remains available offline when the same account is used again. When a different account successfully signs in on that phone, remove the previous account's local account-owned data before displaying the new account's data, to prevent cross-account customer mixing. Keep device-local SIM role settings separate from account-owned data.
- Before sign-out or account replacement, handle pending local outbox changes explicitly: attempt sync when online; if changes remain unsynced, explain that signing into another account will clear the previous account's local data and require an explicit confirmation. Never silently discard pending changes.
- The desired sign-in experience is simple account login. The authentication provider/service is still an implementation choice; login must work with secure password handling, recovery, session revocation, and device authorization.

## Recommended login option

Use a **username and password** to sign in on both the Android app and management website. Require a verified email address at account creation for account recovery; the email is not required at each login. Password reset starts with the username and sends a reset link only to that account's verified email. Always return a generic response so the endpoint does not reveal whether a username exists.

Accounts are created by an administrator through a protected management website. Do not expose public self-registration in the first release. The administrator creates the operator account, assigns a unique username, and records the recovery email; the operator completes setup and changes the temporary password through a secure invitation/reset flow. Admin actions must be authenticated, authorized, rate-limited, and audited.

Use an authentication service/library that supports username + password, verified email, secure reset email, session issuance/revocation, and integration with the Android client and management website. Better Auth is the leading candidate for a prototype, not yet a final selection. Current official documentation describes email/password plus the username plugin, email password resets, admin user creation/password management, and session listing/revocation. The username-to-verified-email reset lookup, native Android token handling, and two-device policy require app-specific backend work and a prototype. The Bearer plugin documentation is currently marked beta; assess it carefully before production use. [Better Auth email/password](https://better-auth.com/docs/authentication/email-password), [username plugin](https://better-auth.com/docs/plugins/username), [email concepts](https://better-auth.com/docs/concepts/email), [admin plugin](https://better-auth.com/docs/plugins/admin), [session management](https://better-auth.com/docs/concepts/session-management), [Bearer plugin](https://better-auth.com/docs/beta/plugins/bearer).

## Account creation and administration workflow

### Initial administrator bootstrap

**Chosen approach:** provision the first admin once through private backend-host access, not through a public website page.

1. Do not provide a public admin registration page.
2. Create the first admin through a one-time server-side bootstrap command run by the project owner from the backend hosting console/deployment environment. It creates the auth identity and admin role directly through trusted server APIs, without a public registration route.
3. The one-time server-side command creates the admin identity and sends a private setup link to the configured owner email. The owner chooses the admin username and password through that link. Expire it after use and disable/remove the bootstrap command/secret immediately after an admin exists.
4. Store the admin identity in the authentication service and grant the admin role server-side. Never put an admin password, database URL, Better Auth secret, bootstrap secret, or privileged API key in Android or website code.
5. Require email verification and MFA for admin access before exposing user-management actions. Provide a recovery and emergency admin lockout procedure.

### Admin-only account creation website

Build a small, separate protected admin area of the management website whose only first-release purpose is operator account administration. It is not a public sign-up page and is not the user-facing management dashboard.

Minimum first release:

- Admin sign-in and sign-out, with verified email and required admin MFA.
- List/search operator accounts and show username, account status, creation date, and authorized-device count; do not display passwords, reset tokens, or full recovery addresses unnecessarily.
- Create operator form: username, recovery email, and optional display name. Backend creates one operator account and sends a single-use, expiring email setup link. The operator chooses their own password; the admin never sees or sets it.
- Suspend/reactivate an account and revoke its sessions/devices, with confirmation and audit history.
- Show device-capacity state (0/2, 1/2, 2/2); device removal immediately frees a slot.
- Generic success/error messaging and server-side rate limits; validate authorization on every backend route, not only by hiding UI controls.
- Audit admin identity, action, target account/device, timestamp, and result. Exclude passwords, reset tokens, and sensitive account data from logs.

Build order:

1. Deploy the auth/API service, database, HTTPS domain, email delivery, and secret storage before exposing the website.
2. Run the one-time first-admin bootstrap from trusted hosting access. Verify login, email, and MFA, then disable bootstrap.
3. Build the admin website against authenticated server endpoints; do not let browser code talk directly to Neon or call privileged auth APIs with secrets.
4. Test that unauthenticated users and normal operators cannot open admin pages or invoke admin endpoints, even by direct HTTP requests.
5. Test operator invitation, expired/used links, username uniqueness, recovery email delivery, suspension, session revocation, device cap, and audit records using test accounts.
6. Only after admin account creation works, implement the operator-facing Android sign-in and data sync.

### Admin creates an operator

1. Admin signs in to a protected website admin area.
2. Admin enters operator username, recovery email, and display name. Backend validates uniqueness, normalizes the username consistently, and rate-limits creation.
3. Backend creates the authentication identity and one-operator account in a transaction or recoverable workflow. The operator receives an expiring, single-use setup link at the supplied email to verify the address and choose their own password; admin must not set or learn the permanent password.
4. Account remains unable to sync until email verification and initial password setup are complete.
5. Audit who created the account, when, and the target account ID; never log passwords, reset tokens, or full recovery links.
6. Admin can suspend/reactivate an account and revoke sessions/devices. These actions require confirmation and are audited.

### Operator login and recovery

- Login fields are username and password. Email is collected/verified at account creation and is not required for routine login.
- Password recovery asks for the username. Backend looks up the verified email privately and sends a short-lived, single-use reset link. Always return the same generic response whether the username exists or not; rate-limit requests and do not reveal or return the email address.
- Reset links open a website flow, validate the token server-side, set the new password through the auth service, and revoke existing sessions according to the selected policy.
- Account management can update the recovery email only after re-authentication and verification of the new address.

### Two-phone device administration

- Backend allows a maximum of two active authorized phones per operator account. Enforce this atomically during device registration, including simultaneous sign-ins.
- **Settings → Devices** lists each authorized phone with a user-friendly device name/model, authorization date, last successful sync, and remove/revoke action.
- Revoking a device immediately blocks its next API/sync request and frees a slot. Use short-lived credentials or online validation so a revoked phone cannot continue syncing indefinitely from cached credentials.
- The device list and two-device slot policy are app-specific backend behavior; do not assume an auth library's session list alone provides a secure device registry or atomic device cap.

- Require email verification before enabling cloud data access.
- Allow sign-in with username and password; collect email for verification and recovery.
- Provide password reset by entering username and sending a reset link to the account's verified email; never reveal account existence and never ask support staff to retrieve or set a user's password.
- Allow long unique passphrases and password managers; rate-limit repeated login/reset attempts.
- Offer MFA for account owners/admins, preferably required before enabling remote recharge controls.
- Keep core local app functions available when signed out or offline.
- Use short-lived access tokens and revocable refresh sessions. Store Android refresh credentials in Android secure storage; use secure, HTTP-only, same-site cookies for the website where supported.
- Require re-authentication for sensitive actions such as changing recovery credentials, revoking devices, or changing remote-recharge permissions.

This is the recommended starting choice, not a provider selection. Select the identity vendor after comparing Android SDK support, web integration, account recovery, MFA, cost, and data-region needs. Do not implement custom password storage as part of the first version. If a custom auth service is ever chosen, follow modern salted password-hashing guidance such as Argon2id and obtain a security review. [OWASP Password Storage guidance](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)

## Decisions still required before implementation

- Prototype Better Auth username/password login, admin-created operator, email verification, username-based recovery, Android token storage, session revocation, and two-phone enforcement end to end; then make the provider decision.
- Decide whether operator accounts need MFA and establish the recovery process for a lost email account.
- Choose the exact account setup invitation expiration and whether an unverified account can sign in locally without syncing.
- Define the initial admin emergency recovery/lockout procedure.

## Security requirements

- The Android app must never contain database credentials or privileged server keys.
- The app and website must authenticate against the same identity provider and backend account mapping.
- The backend must verify identity and enforce account ownership on every read and write.
- Tokens must be stored using Android's secure storage facilities, refreshed safely, and revocable.
- A signed-in account must never expose another account's customers, transactions, or settings.
- Authentication and ordinary data sync must not trigger or approve USSD actions. Only a command submitted through the authenticated project website/backend may request a recharge, and the phone must independently validate it and require local confirmation as described in [Remote management website](../10-website/00_REMOTE_MANAGEMENT_WEBSITE.md).

## Implementation outline for a later version

1. Prototype and select the authentication service against the requirements above.
2. Implement secure first-admin bootstrap, then admin-only operator creation and invitation/recovery email delivery.
3. Define API authorization, two-device registration/revocation, and account-isolation tests before connecting app screens.
4. Add Android and website sign-in, sign-out, session expiry, username-based password recovery, and clear error handling.
5. Add account switching behavior that prevents data from one account appearing in another account's local view.
6. Test token expiry, revoked devices, two-device limit races, offline use, account switching, recovery, and isolation using simulated accounts and data.

Coordinate this plan with [Neon/PostgreSQL synchronization](../08-data-backend/01_NEON_POSTGRESQL_SYNC.md) and [Privacy, retention, and data deletion](../07-privacy/00_PRIVACY_AND_DATA_DELETION.md) before implementation.

For the per-phone Amtel and payment-receiving SIM setup flow, see [Multi-phone setup and SIM roles](01_MULTI_PHONE_SIM_SETUP.md).
