# Multi-phone setup and SIM roles

Status (refreshed 2026-12-17): **Partially implemented — account login, device registration, customer sync, readiness/reporting, explicit Amtel-unavailable role, and device revocation are implemented; full SIM-role UI, operator website views, cross-phone routing, and rollout verification remain pending**

## Open questions before implementation

1. Finalize the exact payment-provider list shown in the SIM setup UI based on the active SMS parsers.
2. Define the device capability states and freshness window (ready, absent, needs setup, stale/offline), including routing behavior when status is stale.
3. Decide whether one SIM can be assigned to multiple payment providers and how ambiguous Android SIM labels are confirmed.
4. Define behavior if a payment SIM is removed while SMS processing is enabled, including user notification and recovery.
5. Confirm the destination for a synced eligible transaction when both authorized phones report Amtel sending ready.

Settled choices: the actual Android subscription ID stays local; each device syncs a minimal role/capability report; one account can authorize at most two phones; a phone marked without Amtel sending cannot execute local USSD. An unselected Amtel SIM and the explicit “Amtel SIM is not on this device” role both block sending; an off master switch also blocks sending, and the queue never falls back to the phone’s default SIM.

## Current implementation snapshot (2026-12-15)

- Android login, encrypted session storage, device enrollment, two-device cap, device revocation API and Needs-attention handling, explicit Amtel-unavailable role, and customer-only sync are implemented in the current branch.
- Connected-network WorkManager background customer sync and the admin device list/revocation endpoint are implemented; unit/instrumentation verification remains pending.
- Full per-role SIM setup UI, website customer/transaction views, and cross-phone recharge routing remain future work. Production infrastructure is deployed; production operator and cross-phone verification remain pending.

## Goal

Allow one operator to use the same account and synchronized customer/payment data on multiple authorized phones, while configuring the SIM cards available on each phone independently. A phone may have an Amtel SIM, one or more payment-receiving SIMs, both roles on one SIM where supported, or no SIM for one of the roles.

## Core rule: account data and phone configuration are different

- **Account-synced data:** customers, payment-number mappings, transactions, unknown payments, ignored numbers, and approved bundle configuration.
- **Phone-local configuration:** Android subscription ID and actual SIM selection. Each phone reports a minimal account-visible capability for its roles (Amtel sending ready/not ready; payment providers monitored/not monitored) so the operator and backend know which device can process or send work. Do not sync subscription IDs, raw SIM identifiers, or one phone's SIM selection to another phone.
- Never sync a SIM slot/subscription ID as a usable selection to another phone. Android subscription IDs are device-specific and can change when SIMs are moved. Each phone maps its own installed SIMs to required roles and syncs only the role-level readiness/capability state, together with the operator's customer/payment data.
- Keep SIM/PIN credentials and device-specific permissions local. A missing SIM role on one device must not disable or overwrite that role on another device.

## When setup happens

1. The operator signs in on a phone and authorizes it as a device for their account.
   The account allows at most two authorized phones at a time. If both slots are occupied, show the operator the registered devices and require them to remove one from **Settings → Devices** before authorizing another phone.
2. The phone performs its initial incremental data sync. Local Room remains usable while this runs.
3. The app opens a per-device **SIM setup** flow before enabling automatic recharge on that phone. The operator can also open it later from **Settings → SIM & Payments**.
4. Configure the Amtel sending SIM and payment-receiving SIM roles separately. The app reads available Android SIMs and displays each carrier/slot label where Android exposes it; the operator confirms the assignment.
5. For any role not available on this phone, select the explicit checkbox **Not on this device**. The phone records that role as intentionally unconfigured, rather than guessing or inheriting another phone's SIM selection.
6. Show a per-device setup summary and allow editing at any time. Do not turn on automation or imply a role is ready until its required permissions and SIM assignment are present.

## Proposed Settings interface

Place a **SIM & Payments** card in Settings, with account-level sync status shown separately in **Settings → Sync**.

```text
SIM & Payments                         This phone

Amtel recharge SIM
[ Choose SIM: SIM 1 — Amtel             v ]
[ ] Amtel SIM is not on this device
Used only to send Amtel USSD recharges from this phone.

Payment SMS SIMs
Sahal   [ Choose SIM: SIM 2              v ]
[ ] Sahal SIM is not on this device

EVC     [ Choose SIM: SIM 2              v ]
[ ] EVC SIM is not on this device

ZAAD    [ Choose SIM: Not configured     v ]
[x] ZAAD SIM is not on this device

Device setup: 2 payment sources ready · Amtel sending ready
```

The exact provider list must match the SMS parsers and supported payment sources in the app. A provider row should appear only for a supported source. If one SIM receives multiple providers' SMS, it may be assigned to more than one payment source. Provider SIM selection controls SMS attribution/monitoring only; it must never decide which customer payment number matched or cause a recharge by itself.

### Selection behavior

- Selecting a SIM clears **Not on this device** for that role.
- Checking **Not on this device** clears the local SIM selection for that role and marks the role intentionally absent on this phone.
- A role must have exactly one local state: selected SIM, explicitly not on this device, or not yet configured.
- Explain that disabling or removing a SIM later may require the operator to revisit setup.
- If Android reports a selected SIM disappeared or its subscription changed, mark that role **Needs setup**. Do not silently choose another SIM.
- Show SIM labels carefully because carriers may expose incomplete or duplicate names; include slot/phone-account detail when available and require operator confirmation.

## Phone 1 / Phone 2 example

### Phone 1

- Amtel recharge SIM: SIM 1 selected.
- Payment SMS (Sahal/EVC/ZAAD): assign the SIM that receives those messages, provider by provider; one SIM can serve multiple providers.
- Sign in to the operator account and sync shared customer/transaction data.

### Phone 2

- Sign in to the same operator account and authorize Phone 2.
- Initial sync brings in the same customers and payment-number mappings.
- Amtel recharge SIM: check **Amtel SIM is not on this device** if Phone 2 has no Amtel SIM. This only marks Phone 2's local role; Phone 1's Amtel SIM remains configured.
- Payment SMS roles: choose the SIM installed in Phone 2 for Sahal/EVC/ZAAD, or check **not on this device** independently for any provider absent from Phone 2.
- Phone 2 can still view synced data. Automatic SMS processing and local USSD sending are available only for roles actually configured and permitted on Phone 2.

## Runtime and safety behavior

- Automatic recharge is a per-device setting and requires a valid local Amtel SIM selection, required permissions, and the operator's existing local automation controls. A phone with **Amtel SIM is not on this device** cannot send USSD recharges.
- Do not fall back to the default SIM when no valid Amtel SIM is selected or when **Amtel SIM is not on this device** is set. Turning the master switch off must also stop pending recharge dispatch.
- Payment SMS intake is evaluated per provider and device-local receiving-SIM assignment. If a provider is explicitly marked absent, that phone must not claim it is monitoring that provider's SIM. Other authorized phones continue normally.
- Keep all transaction validation, trusted-sender checks, deduplication, manual-review rules, and local recharge confirmation safeguards.
- A synchronized customer/payment record never triggers USSD. Sync and SIM assignment are separate from recharge commands.
- Website-originated recharge commands remain a separate future stage. If implemented, they target a specific authorized device and require that device's Amtel role to be ready plus local confirmation.
- On logout, account data handling follows the approved sign-out policy, but device-local SIM choices remain associated only with that installation. If another operator signs in, never expose or apply the previous account's cloud data or settings.

## Data model implications

- Add a stable server-side device record for account authorization/revocation, but keep Android subscription identifiers and SIM role selections local to the installation.
- Store the device's minimal role-level readiness/capability in the server device record so eligible transactions can be routed to a phone with Amtel sending configured. Update that status when SIM setup changes and mark it stale/unknown when the device has not checked in for an agreed period.
- Enforce the two-device limit on the backend when registering a device; handle simultaneous sign-ins atomically so two requests cannot claim the final slot.
- Revoking a phone takes effect on its next server request. An offline revoked phone cannot receive new account changes; on reconnect it must be denied sync and guided through account/device authorization again. Do not remotely disable its local SIM hardware configuration.
- Add a local Room-backed device-settings model only if current DataStore settings cannot represent provider-to-subscription assignments safely. If Room schema changes are needed, add explicit migrations and update `DATABASE.md`.
- Do not store SIM selections in shared customer, account, sync-event, or cloud configuration tables.
- Sync account-owned customer/payment numbers, but review their privacy, encryption, retention, and deletion policy before enabling cloud storage.

## Implementation order

1. Confirm the account model: one operator, multiple authorized devices; specify device revocation and logout behavior.
2. Inventory current Android SIM discovery, subscription selection, SMS delivery behavior, providers, and local settings. Verify dual-SIM and single-SIM behavior on supported Android versions.
3. Finalize the per-device role model and Settings copy, including the exact providers shown and the explicit **Not on this device** state.
4. Implement authenticated account/device enrollment and account-scoped initial sync, without changing recharge behavior.
5. Implement device-local SIM role setup and readiness reporting; do not infer another phone's configuration.
6. Add tests for two phones with different SIM layouts, one phone missing the Amtel SIM, a payment SIM absent from one phone, SIM removal/replacement, account switching, offline setup, and revocation. Use simulated SMS and recharge data only.
7. Verify on physical dual-SIM and single-SIM devices before enabling automation for the new setup flow.
8. Consider website recharge commands only as a separately approved stage after device targeting and SIM readiness safeguards are complete.

## Acceptance criteria

- Phone 1 and Phone 2 can use the same operator account and see the same synchronized customers and history.
- Each phone independently selects its local Amtel sending SIM and each supported payment-receiving SIM.
- Checking **Not on this device** on Phone 2 does not clear or alter Phone 1's SIM assignment.
- A phone without an Amtel SIM cannot send a recharge and clearly reports that local capability as unavailable.
- Changing or removing a SIM never silently routes USSD or payment SMS handling to another SIM.
- Local workflows and unsynced local data remain available offline; account sync resumes safely when connectivity returns.
