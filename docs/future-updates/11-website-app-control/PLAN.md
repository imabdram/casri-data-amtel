# Control Website — Full App Duplicate Plan

Status: **plan only (not implemented)**.
Date: 2026-12-31 (updated 2027-01-01).

## 1. Goal

The control website (`control-web/`, deployed at `casri-data-control.vercel.app`) must be a **full copy of the casri data amtel Android app**. It has the same screens, the same tabs in the same order, the same labels, the same layout, the same colours, the same components, and the same flows. A user who knows the app must be able to use the website without learning a new interface.

The website is not a dashboard with tables and forms. It is the app, shown in a browser, connected to the same account through the same backend.

**One interface rule:** if the app shows it, the website shows it in the same place with the same words. A difference is allowed only when the item must stay on the phone. Those cases are listed in Section 8 and each has a fixed replacement.

**No alerts on the website:** the website shows no alerts of any kind. No push notifications, no browser notifications, no pop-ups for events, no toasts, and no badges for new or finished items. Command results appear only in the page itself when the user opens or refreshes that screen. This stays true after launch too.

## 2. What "duplicate of the app" means (definition of done)

The website is done only when all of these are true:

1. The bottom bar has the same five tabs in this order: **Dashboard**, **Unknown**, **Customers**, **Transactions**, **Settings**. Same icons, same labels, same selected state.
2. **Account** and **Debt** open as pushed detail screens, with a back action and no bottom bar, exactly like the app.
3. Every screen has the same header: same title, same subtitle, same action buttons, same back arrow.
4. Every list card, stat card, chip, search field, segmented control, button, banner, dialog and bottom sheet uses the same layout and the same words as the app.
5. Every dialog and sheet in Section 6 exists on the website with the same buttons and the same order.
6. Every empty state, loading state, error state and needs-attention state uses the same text as the app (`app/src/main/res/values/strings.xml` is the source of truth for copy).
7. The same theme tokens are used (Section 7): light and dark theme, brand red accent, warm paper surfaces, same spacing and rounded corners, same motion curve and durations.
8. The same navigation rules apply: tapping the active tab scrolls that screen to the top; switching tabs keeps each tab's own state; screen transitions use the app's fade and slide rules; the last open tab is remembered.
9. Actions that change data or move money work through the same command path as the existing plan (phone executes, website reports status). An action never looks finished before the phone confirms it.
10. No screen shows a feature that the app does not have. No new "website-only" page is added unless it is in Section 8.
11. On a wide screen the app column stays centred at a phone-like width (max 480px) so the layout does not change. On a narrow screen it fills the width like the phone.
12. Screens that need phone-only state (permissions, SIM, app lock) show the status of the selected command device in the same card layout, with a clear "On phone only" note. They never look broken or fake.

## 3. Decisions kept from the earlier plan

These choices stay. This plan only changes the website user interface requirement.

- **Same backend:** `admin-web` backend and API. Do not run a second backend against the same database.
- **Same database:** the existing Neon database and `app.*` schema. Add new migrations only; never rewrite applied migrations.
- **Same accounts:** sign in with the same username or email and password as the app (Neon Managed Better Auth, trusted origin for the control domain).
- **No APK change needed** for the current control features. Old APKs keep working.
- **Admin website stays** for operator creation and admin tasks until the new site has those pages tested. Do not turn it off early.
- **Who can control:** each user controls only their own account. Admin does not control other users' accounts from the normal pages.
- **Command device:** the user picks the command device in Settings (one device, or all devices for safe commands). Default and fallback is the last-login active device. Do not auto-switch until the user changes it. If the selected device is removed, fall back to the last-login active device.
- **Money target:** money commands always go to one device only. Never send a money command to all devices.
- **Money actions from the website:** allowed in Phase C. The phone executes locally; the server never sends USSD. **No phone confirmation** (user decision). Keep strict controls: one-device target, audit log, idempotency, 20-minute expiry, cancel.
- **Expiry:** money and safe commands both expire after 20 minutes, which covers the phone's 15-minute background sync.
- **Apply timing:** commands and settings apply when the phone syncs or checks in.
- **Background sync:** the app syncs even when closed (WorkManager) as the OS allows.
- **Logout:** signing out auto-removes the device from the active list and wipes local app data after safe settle, as already decided.
- **Privacy:** no raw SMS body, no Amtel PIN, no SIM subscription IDs, no auth secrets on the website or in sync payloads.

## 4. App map to copy

This is the complete list of app screens from `presentation/navigation/AppNavHost.kt` and `MainActivity.kt`. Every item gets a website route.

| # | App screen / state | Web route | Type | Bottom bar |
|---|---|---|---|---|
| 1 | First-run sign in (`FirstRunSignInScreen`) | `/sign-in` | Full screen | No |
| 2 | Permission onboarding (`PermissionOnboardingScreen`) | Not copied; see Section 8.2 | — | — |
| 3 | App lock (`AppLockScreen`) | Not copied; see Section 8.3 | — | — |
| 4 | Dashboard tab (`DashboardScreen`) | `/dashboard` | Tab | Yes |
| 5 | Unknown tab (`UnknownPaymentsScreen`) | `/unknown` | Tab | Yes |
| 6 | Customers tab (`CustomersScreen`) | `/customers` | Tab | Yes |
| 7 | Customers — Ignored tab | `/customers?tab=ignored` | Tab sub-view | Yes |
| 8 | Transactions tab (`TransactionsScreen`) | `/transactions` | Tab | Yes |
| 9 | Settings tab (`SettingsScreen`) | `/settings` | Tab | Yes |
| 10 | Account detail (`AccountScreen`) | `/account` | Pushed detail | No |
| 11 | Debt overview (`DebtOverviewScreen`) | `/debt` | Pushed detail | No |
| 12 | Add customer form (`AddEditCustomerForm`, create) | `/customers/new` | Pushed detail | No |
| 13 | Edit customer form (`AddEditCustomerForm`, edit) | `/customers/{id}/edit` | Pushed detail | No |
| 14 | Account sign-in (inside Account screen) | Part of `/account` | Account state | No |
| 15 | Forced password change | `/change-password` | Full screen | No |

Route names match the app routes (`dashboard`, `unknown_payments`, `customers`, `transactions`, `settings`, `account`, `debt`) internally so the mapping stays one-to-one.

## 5. Screen-by-screen specification

Each section lists what the app shows, then how the website copies it. "Same" means same layout, same order, same words, same theme tokens. The source file is named so the implementer can copy directly.

### 5.1 Sign in (`/sign-in`, app: `FirstRunSignInScreen`, `AccountScreen.kt`)

- Same brand header: app mark, title "casri data amtel".
- Same title and subtitle as the app ("Sign in to get started").
- Fields: username or email, password. Show/hide password toggle. Same validation messages and same error text.
- Primary button: "Sign in" with busy label while working.
- Offline and "online not available" banners use the same warning banner component and text.
- After sign-in: if `passwordChangeRequired` is true, go to `/change-password`. Else go to `/dashboard`.
- No "create account" link. Accounts are created by the admin, as in the app.
- Trusted origin notice: the control domain must be added to Neon Auth trusted origins before this screen works.

### 5.2 Forced and normal password change (`/change-password`, app: `PasswordChangeContent`)

- Same title and explainer for the two cases: first sign-in ("set password") and normal change ("change password").
- Three fields: current password, new password, confirm password. Same show/hide toggles.
- Same validation: minimum 10 characters, new password differs from current, both new fields match. Same inline error text under each field.
- Primary button and a back action when the change is not forced. When forced, there is no back action and no bottom bar.
- On success, go to the account or dashboard state as the app does.

### 5.3 Dashboard (`/dashboard`, app: `DashboardScreen.kt`)

Copy in this order:

1. **Header:** title "casri data amtel", same subtitle, same header actions (open Account avatar/person icon).
2. **Balance hero card:** the brand gradient card with the Amtel EVC balance as the hero figure, the hairline rule, and the inline wallet row under it (MyCash and any other wallet balance). Same "Not received yet" text for missing wallets. A wallet older than 24 hours is hidden, same as the app.
3. **Top-up action:** the small "Top up · *930#" action shown only when the EVC balance is under $2. On the website it is a money command that asks the phone to open the interactive top-up menu; it is hidden when the selected phone is not ready. Show the same inline failure note if the command cannot be sent.
4. **"Since you left" strip:** same text and counts (recharges, unknown payments since last Dashboard visit). Hidden when there is nothing to show, same as the app. "View" opens the matching tab.
5. **Phone status card:** one card with the automation status, the online/sync status, one status dot, and the "Check settings" action that opens `/settings`. The text is the selected command device's reported status (ready, not ready, offline, last seen).
6. **Today section:** title "Today Sales", the confirmed count and exact money, the recharged total, the quiet Pending and Failed stats, and the recent activity receipt footer with the red "Confirmed" stamp. Same money format (`$10.25`, exact two decimals).
7. **Master auto-recharge switch** stays where the app has it (Dashboard control / Settings as in the app). On the website the switch writes an account setting command and shows "Pending on phone" until the phone acks it. It never flips optimistically.

Data comes from the account sync snapshot plus the device status report (Section 9). If a value has never been reported by a phone, show the same empty text as the app, not zero as a fact.

### 5.4 Unknown tab (`/unknown`, app: `UnknownPaymentsScreen.kt`)

- **Header:** title "Unknown payments" with the same subtitle count. Same "Select" / "Cancel" text action in the header.
- **Search:** same `CasriSearchField` (48dp height, same placeholder).
- **Filter chips:** provider chips (All, EVCPLUS, Sahal, Zaad, MyCash). Same "Group by payer" toggle, shown only when a payer repeats. Same newest-first order rule.
- **Select mode:** checkboxes on cards, Select all / Deselect all for the visible list, bulk bar with Ignore and Dismiss counts. Selection is derived from the visible list, as in the app.
- **Payment card:** sender name (when present), paying number in large type with call and copy actions, amount in primary colour, provider label, the reason line (`unknownPaymentReason`: no matching customer, number shared by several customers, customer disabled, or the customer that now owns the number), then:
  - "Add customer" primary button (opens the add form pre-filled with the payment number and name).
  - "Match to existing customer" text button, shown only when a matching customer name exists. Opens the same searchable match dialog; matching never recharges.
  - "Ignore" and "Dismiss" outlined buttons in the same 30/70 row.
- **Dialogs:** Match customer dialog (search, customer rows, confirm), Ignore number dialog (same text and confirm/cancel).
- **Undo snackbar:** same text and Undo action for single and bulk Ignore and Dismiss. On the website Undo sends the matching restore command; it is not a local-only undo.
- **States:** same three empty states ("No unknown payments", "No payments today", "No matching payments") with the same Clear filters action when filters are on.
- On the website, "call" is not available. Keep the copy action and show the phone number as text. No dialer link is added.

### 5.5 Customers tab (`/customers`, app: `CustomersScreen.kt`)

- **Header:** title "Customers" with the same dynamic subtitle, segmented control for **Customers / Ignored** tabs (same counts in the labels), search field, sort icon menu, filter chips, and the Add button.
- **Search:** same numeric normalization (leading 0 and country code accepted).
- **Sort menu:** Name A–Z, Recently added, Most recharged, Least recharged.
- **Filter chips:** All, Active, Paused, and one chip per plan. All clears both status and plan. Same toggle-off behaviour.
- **Customer card:** same ledger layout: name, red plan stamp, paying number and recharge number line (`payment → Amtel`), status dot, single-line history summary, and the quiet "Owes $X.XX" debt line when the customer has debt.
- **Add button:** same filled primary button with plus icon in the header. It hides in Select mode. It is not a floating action button in this version of the app.
- **Select mode:** header Select / Cancel, per-card checkboxes, Select all / Deselect all for the visible list, bulk bar with Pause / Activate and Delete with exact counts. Same snackbar Undo for bulk delete and for pause/activate restore. Back (browser back) exits Select mode, same as Android Back.
- **Customer details sheet:** opens as the bottom sheet (web: bottom sheet on mobile, the same sheet as a centred modal on desktop). Same content:
  - Name, plan, save-to-contacts action (web: copy contact text; no contacts write).
  - Three stats: Recharged, Recharges, Last.
  - Debt card when debt is above zero.
  - History divider: "History" button loads the ten newest transactions on demand; same list rows.
  - Four equal-width actions in two rows: **Recharge now / Edit**, then **Delete / History**. Same enabled and disabled rules and same pause state text.
- **Add / Edit customer form:** same full-screen form: header with close, 2×2 compact plan cards with mono USSD keycaps and zone, numbers section, recharge section, debt field, helper text, error banner, duplicate-number check, confirmation step (`CustomerConfirmationContent`), and the bottom action bar. Same save rules and same messages. On the website the same validation runs on the server too, and the write goes through a customer sync event so the phone applies it with the same latest-edit-wins rules.
- **Bundle picker sheet:** same sheet for "Recharge now": bundle list with expiry time remaining and the same confirm step. On the website, confirming sends a `queue_recharge` command (Phase C); it does not send USSD.
- **Customer debt sheet:** same content: current balance, actions **Add debt**, **Record payment**, **Set balance** with preview and confirmation, note field, history, and reversible events with confirmation. Each action becomes a debt command that the phone applies through its existing debt ledger.
- **Ignored tab:** same list (normalized number, sender name, ignored time) and same empty state "No ignored numbers". Remove action sends the command; no direct local delete.

### 5.6 Transactions tab (`/transactions`, app: `TransactionsScreen.kt`)

- **Header:** title "Transactions", same subtitle with today count and totals, same search field.
- **Filters:** same status and provider filter chips and Clear filters action.
- **List:** same transaction rows (`TransactionRow`: title, status badge, amount, phone, provider, time), paged load with the same "Loading more" line and append-error retry row, same "End of list" text. Same pull-to-refresh gesture (web: pull gesture on touch, plus the same Refresh action).
- **Details sheet:** same content: title, amount, provider, customer line, status card with the same copy ("Needs review", "Applied to debt", "Check the Amtel balance", "Recharge not completed"), detail lines (plan, USSD code masked as on phone, times, reference), and the same actions:
  - **Retry recharge** when failed.
  - **Retry anyway** after the balance check warning for uncertain transactions.
  - **Approve & Send** for manual-review transactions.
  - **Send bundle** for manual sends, opening the same bundle picker.
  - **Dismiss transaction** text action.
  - **Close** for confirmed transactions.
- Each action is a money command against the selected transaction. Same confirmation dialog text before sending. Same "Requested from website" origin label on rows created from the website (new label, see Section 11).
- Raw SMS body and USSD payloads are never shown on the website, even if the phone has them. The detail sheet omits those lines on web with no placeholder.
- **Bundle picker:** same sheet and same expiry display as in the app.

### 5.7 Settings tab (`/settings`, app: `SettingsScreen.kt`)

The app Settings is a scroll of collapsible `SettingsSection` cards. The website keeps the same cards, same order, same titles and subtitles, same collapsible behaviour. Each setting is tagged in code as one of: **Account setting** (web edits it and the phone applies it), **Device status** (read-only from the command device report), or **Device only** (not editable on web, shows the phone's value and the note).

Sections in order:

1. **Online account card:** same title, status text ("Signed in as …", "Signed out"), optional note, and **Manage account** action that opens `/account`. Uses the website session; the app's device session is separate and not shown as web session.
2. **Customer debt:** same title, subtitle, and button opening `/debt`.
3. **SIM Cards** (device only): Amtel SIM, payment SMS source, Amtel PIN section. Show the selected phone's reported values where safe (SIM role set or not, payment SMS source selected or not). Never show the PIN. The PIN field and SIM pickers are replaced by the note "Set on the phone" and a "Reload SIMs" command that asks the phone to refresh its SIM list.
4. **App lock** (device only): switch, PIN field, biometrics switch. Shown as the phone's reported state with the note "Set on the phone". The website has no app-lock PIN.
5. **Permissions & background** (device status): same list of items (Receive SMS, Read SMS, Make phone calls, Read phone status, Notifications, overlay permission, USSD dialog confirmation), each with the same status chip (Granted / Missing / Not needed) from the device report, and the same `BackgroundOperationGuidance` text about battery optimization and locked screens. The "Allow" and "Open settings" buttons do not exist on web; show the same instruction text instead.
6. **Overlay countdown** (account setting): same slider/choice 0/5/10 seconds, same helper note. Sends a setting command.
7. **Recharge timing** (account setting): USSD delay, manual review window, and **Auto-retry after interrupted call** switch, with the same helper text and same defaults. Sends setting commands.
8. **Data backup** (account-level on web): same title, subtitle and explanation. **Backup now** becomes "ask phone to upload a backup" (Phase B, safe command); **Restore** is not available from the web because it overwrites phone data. Show the phone's last backup time from the device report and the note that restore runs on the phone.
9. **Import customers** (account-level on web): same title, subtitle, "Download sample" and "Import" flow. File picker works in the browser. The import uses the same CSV rules, same preview, same error messages, and writes customers through sync events. "Export customers" downloads the same CSV shape.
10. **Appearance** (account setting): same theme choices (System, Light, Dark) with the same labels. The website follows the chosen theme; System follows the browser or OS setting.
11. **App info footer:** same centred footer "casri data amtel" in lowercase and "Version <name>". The phone version comes from the device report. The website shows its own "Website <version>" line directly under it. **Check for updates** is phone-only: show "Updates are checked on the phone".

The Device-only sections show a small "On phone only" pill in the same status pill style. They are not greyed to the point of looking disabled; the reported status stays readable.

### 5.8 Account screen (`/account`, app: `AccountScreen.kt`)

Pushed detail screen: back arrow, title "Account", subtitle as in the app, no bottom bar, full-width content.

- **Signed out state:** same sign-in card as the first-run screen (same fields, messages and button), with the same offline/unavailable banners.
- **Password change state:** same three-field card as 5.2, with **Cancel** to return to the signed-in view and same validation.
- **Signed in state:**
  - Needs-attention banner with the same typed messages and the same action (for example, Retry blocked changes).
  - **Account details card:** avatar, display name, `@username`, email, role/member line, account line, same as the app.
  - **Customer sync card:** relative last sync time, pending/blocked counts, **Sync now**, **Resync everything** (with its confirmation and its note), **Retry blocked changes** when there are blocked events. Actions write commands; the card shows the command state and the phone-reported state separately.
  - **Devices card:** list of active devices (name, app version, last seen, current marker), **Register this phone** is phone-only and not shown; **Remove** sends the existing revoke action with the same confirmation text; the **Command device** choice (Section 3) is here, stored as an account setting, not local-only, because the website needs it too.
  - **Change password** text button.
  - **Sign out** text button with the same dialog: automation-off notice, queued/sending/awaiting-confirmation warnings, and same button labels. On the website sign out ends the browser session; it does not wipe a phone.
  - **Switch operator account:** in the browser, switching accounts signs out and signs in as another account. The app's "Clear and switch" wording and clear-data warning are phone-only; use the same dialog layout with web-accurate text from Section 11.

### 5.9 Debt overview (`/debt`, app: `DebtOverviewScreen.kt`)

- Pushed detail screen: back arrow, title "Debt", same subtitle.
- **Stats card:** Total debt, Customers, Average, Highest (name and amount), same layout and exact money format.
- **Search field:** same debtor search.
- **Debtor list:** same row layout (name, plan and paying number, debt amount in error colour). Tapping a row opens the customer details sheet on `/debt` (same sheet as 5.5), so the debt actions are reachable from here too.
- Empty state when there is no debt, same text as the app.

### 5.10 Add and edit customer routes (`/customers/new`, `/customers/{id}/edit`)

Pushed detail screens that show the same `AddEditCustomerForm` content as 5.5, including the close action, confirmation step, discard-changes dialog, and error banner. Browser back runs the same close or discard rule, not a silent exit.

## 6. Dialogs and sheets to copy

Every one of these must exist on the website with the same title, body, and button order.

| App item | Source | Trigger |
|---|---|---|
| Delete customer dialog | `CustomersScreen.kt` | Delete in details sheet |
| Bulk delete dialog | `CustomersScreen.kt` | Delete (N) in Select mode |
| Discard customer form dialog | `AddEditCustomerForm.kt` | Close with unsaved changes |
| Customer confirmation sheet | `AddEditCustomerForm.kt` | Save customer |
| Bundle picker sheet (customer) | `CustomersScreen.kt` | Recharge now |
| Bundle picker sheet (transaction) | `TransactionsScreen.kt` | Send bundle |
| Customer debt sheet | `CustomersScreen.kt` | Debt in details sheet |
| Match customer dialog | `UnknownPaymentsScreen.kt` | Match to existing customer |
| Ignore number dialog | `UnknownPaymentsScreen.kt` | Ignore |
| Transaction action confirm dialog | `TransactionsScreen.kt` | Retry / Retry anyway / Approve & Send / Send bundle / Dismiss |
| Recharge confirmation dialog | `RechargeConfirmationDialog.kt` | Before any money command |
| Sign-out dialog with work summary | `AccountScreen.kt`, `SignOutWorkSummary.kt` | Sign out |
| Remove device dialog | `AccountScreen.kt` | Remove device |
| Register device info dialog | `AccountScreen.kt` | Phone-only, not copied; show info note on Register in Device list |
| Account switch dialog | `AccountScreen.kt` | Web version with web text |
| Add / update / remove debt confirmations | `CustomerDebtSheet` | Debt actions |
| Cancel command dialog | new (website only) | Cancel a pending command |

Sheets use the same slide-up motion on mobile widths. On desktop widths they stay centred modals with the same content width as the sheet.

## 7. Design system copy (exact tokens)

The website must use the values from the app theme files, not the current blue-grey table styles.

### 7.1 Colour (`theme/Color.kt` → CSS variables)

- Light: background `#F7F4EE`, surface `#FDFBF7`, text `#1F1B16`, secondary text `#5E554A`, outline `#DED7CB`, surface muted `#EFE9DF`, primary `#C22E3D`, primary deep `#6E1621`, rose `#F2DEE0`, success `#16865D`, success container `#DDF3E9`, warning `#946200`, warning container `#F4E8D0`, error `#B3261E`, error container `#F6DEDC`.
- Dark: background `#161513`, surface `#1C1A18`, surface muted `#262421`, text `#EFE9DE`, secondary `#AAA398`, outline `#3D372F`, primary `#DE6772`, link `#F08A93`, success `#5FD3A4`, success container `#10352A`, warning `#F3BE72`, warning container `#3A2A12`, error `#FF8F8F`, error container `#3D1B1B`.
- Brand gradient: light `#C22E3D → #9E2632 → #6E1621`, dark `#A83E49 → #7A2831 → #3C161B`. Use it only where the app uses it: launch mark, the balance hero, primary buttons, and the selected segmented-control item.

### 7.2 Type (`theme/Type.kt`)

Use the app's scale in CSS variables: display 44/36/30, headline 28/24/24, title 20/16/14, body 16/14/12, label. Font family: system sans (same as the app's `FontFamily.Default`). Use tabular figures (`font-variant-numeric: tabular-nums`) for every money, count, and time value.

### 7.3 Spacing, shape, size (`theme/Dimensions.kt`, `theme/Shapes.kt`)

- Spacing: 4, 8, 12, 16, 20, 24, 32. Section rhythm 24 between sections and 8 inside a group.
- Radius: 8 small, 12 field and small shape, 16 card and medium shape, 24 extra large and login card. Pills 8 (status pill).
- Button height 48, min touch target 48, avatar 44, small icon 18, medium icon 20.

### 7.4 Motion (`theme/Motion.kt`)

- One curve: `cubic-bezier(0.22, 1, 0.36, 1)`.
- Fast 180 ms: tab crossfade, button and chip feedback, exits.
- Standard 300 ms: Account and detail screens enter with fade plus quarter-width slide; they leave in 180 ms.
- Collapsible Settings sections fade, they do not animate height.
- Respect `prefers-reduced-motion`: switch to a short fade only.

### 7.5 Layout and components

Copy the shared components from `presentation/components/` into web components with the same names and props where it makes sense:

`CasriScreenHeader`, `CasriScaffold` (header plus bottom bar), `CasriCard`, `CasriButtons` (primary gradient, secondary, text action), `CasriSearchField` (48 high), `CasriSegmentedControl` (36 high items), `CasriSettingsComponents` (`SettingsSection`, `CasriSwitchRow`, `CasriValueRow`, `CasriPinField`), `CasriStates` (loading, empty, error, banner), `StatusBadge` / `CasriStatusPill`, `SectionHeader`, `CustomerCard`, `TransactionRow`, `NumberActions`, `CasriAvatar`, `SyncPullToRefresh`, `BalanceHero`, `BackgroundOperationGuidance`.

Rules from the app UI pass stay:

- Warm neutral surfaces, brand red as the single accent.
- Quiet status rows and status pills, not saturated filled chips.
- Outlined bottom-nav icons, selected icon and label in primary with surface-variant indicator.
- Exact two-decimal money format everywhere (`$10.25`). Same date and relative-time helpers as the app (`presentation/format/Formatters.kt`).
- Icons: use the Material Symbols outlined set to match the Compose outlined icons. Do not mix icon styles.

### 7.6 Shell

- Same `CasriScaffold` structure: fixed header at top, content scroll between, bottom navigation at the bottom on the five tab routes.
- Content column max width 480px, centred on wide screens. On phone width it fills the screen.
- The existing `control-web` top bar, table dashboard and CSS in `src/app/page.tsx` and `globals.css` are replaced, not kept.
- Hash or path routes are fine, but each screen keeps a real URL so browser back, refresh and deep links match Android back and state.
- Tab state (scroll position, filters, search) is kept per tab for the session and saved for the remembered tab. Tapping the active tab scrolls to the top, same as `TAB_RESELECT_KEY`.

## 8. Phone-only parts and their web replacement

These cannot be copied because they need the phone hardware or the phone's local data. Each has one fixed replacement.

### 8.1 Phone-only items

- Android permissions (SMS, phone, notifications, overlay, accessibility).
- SIM card detection, SIM choice, Amtel PIN entry and storage.
- App lock PIN and biometrics.
- USSD sending and interactive USSD menus.
- Saving a customer to phone contacts.
- The interactive cancel overlay before a recharge.
- Battery optimization exemption.
- Phone-local notifications. The website has no alerts at all: no push notifications, no browser notifications, no event pop-ups, no toasts and no badges. Command results show only in the page itself, as row text and status chips.
- App update check and APK download.
- Phone backup restore.

### 8.2 Onboarding screen

Not copied. The website has no permissions to grant. The first-run sign-in is the only onboarding the website needs. Device setup status is shown read-only in Settings (5.7) and the Dashboard phone status card (5.3), using the same checklist items, status chips and guidance text.

### 8.3 App lock

Not copied. The website relies on the account session and the password-change rules. The app-lock state is shown read-only in Settings. Add a web session timeout of 30 minutes of no activity with a sign-in again screen in the same style as the app sign-in. This is the only web-only security screen.

### 8.4 Update check

Settings footer shows the website version. The phone version is shown from the device report. No update button on the website.

## 9. Data and API needs

The website must show the same data as the app. Most tables already sync to the backend. This is what each screen reads and what is missing today.

### 9.1 Data read by the website

| Screen | Data | Source |
|---|---|---|
| Dashboard | Balances, today totals, recent activity, since-you-left counts | Synced tables plus device status snapshot |
| Unknown | Unknown payments, customers for matching, ignored numbers | Synced tables |
| Customers | Customers, recharge summaries, per-customer history, ignored numbers, debt balances and history | Synced tables; debt history from `debt_events` |
| Transactions | Transactions, filters, details, bundle list | Synced tables plus current bundles |
| Settings | Account settings, device status snapshot, last backup time | New device report + new account settings |
| Account | Session, devices, sync state, outbox counts, resync state | Existing device/account APIs plus outbox counts in the device report |
| Debt | Debtor list and stats | Derived from customers with debt |

### 9.2 Gaps to close on the server

1. **Device status report.** Extend the existing device info/register path with a sanitized, versioned snapshot: automation ready state and reason, online state, wallet balances and timestamps, today totals, permission status per item, overlay countdown, SIM role set flags (not IDs), app-lock enabled flag, app version, last sync time, pending and blocked outbox counts, last backup time. No raw SMS, no PIN, no SIM IDs.
2. **Account settings model** (already planned): master switch, overlay countdown, USSD delay, manual review window, auto-retry after interrupted call, appearance, command target mode and device. Each with `updatedAt` and audit who changed it.
3. **Commands needed for screen actions.** Extend the existing command types (Section 10).
4. **Debt events on the website.** Make sure debt events and reversals from the phone sync to the backend, so the customer debt sheet on web shows the same history. If they do not sync today, add them to the sync contract.
5. **Customer form validation parity.** Same number rules (`CustomerNumberRules`), same duplicate-number checks, same plan/bundle checks on the server before writing the customer event.
6. **Per-customer recharge summary** for the details sheet: confirmed total, count, last time. Compute from synced transactions or return from the API.

### 9.3 Real-time behaviour

- After every website action, show the same loading state, then "Pending on phone" until the phone acks.
- Poll or subscribe while a screen is open so phone acks and sync pulls update the card, list, and status without a page reload.
- A lost connection shows the same warning banner as the app and never loses typed form input.

## 10. Action-to-command matrix

All mutating actions go through the command queue. The website never writes synced tables directly except through the documented sync-event path for customer/ignored/debt data, and even then it must behave as a normal edit with `updatedAt`/`entityVersion`.

| Action | Type | Target | Expiry | Risk |
|---|---|---|---|---|
| Sync now | `sync_now` | Selected or all safe | 20 min | Safe |
| Resync everything | `resync` | Selected | 20 min | Safe, confirm |
| Retry blocked changes | `retry_blocked` | Selected | 20 min | Safe |
| Change settings (Section 5.7) | `set_setting` | Selected or all safe | 20 min | Safe |
| Set command device | `set_setting` | Account setting, immediate | — | Safe |
| Remove device | existing revoke API | One device | — | Safe |
| Reload SIMs | `refresh_sims` | Selected | 20 min | Safe |
| Backup now | `backup_now` | Selected | 20 min | Safe |
| Customer add/edit/delete | customer sync event + `customer_upsert` ack | Selected | 20 min | Data |
| Ignore/settle unknown payment, undo | `unknown_payment_resolve` / restore | Selected | 20 min | Data |
| Ignore number / remove ignored number | `ignored_number_change` | Selected | 20 min | Data |
| Debt add/payment/set/reverse | `debt_action` | Selected | 20 min | Money data |
| Recharge now / Send bundle | `queue_recharge` | One device | 20 min | Money |
| Retry / Retry anyway / Approve & Send | `review_action` | One device | 20 min | Money |
| Dismiss transaction | `dismiss_transaction` | Selected | 20 min | Data |
| Top up USSD menu (*930#) | `top_up_menu` | One device | 20 min | Money |
| Import / export customers | same sync-event path, no command | — | — | Data |

Rules for every command:

- Idempotent by `command_id`.
- Device accepts only commands for its own account and device.
- Reject when the device is revoked, signed out, wrong account, or needs a password change.
- Money commands require the phone's local master switch, permissions, USSD gate, and selected SIM to pass. The website only reports the phone's result.
- Dangerous actions require typed or explicit confirmation using the app's dialog layout, not a browser `confirm()`.
- A pending money command shows a **Cancel** action in the same style as the app text action until the phone picks it up. The existing command cancel route is used.

## 11. Website-only text and small differences

Exact strings to use, so the interface stays consistent:

- Status pill for a command: `Pending on phone`, `Applied`, `Failed`, `Expired`, `Cancelled`.
- Origin label on a row created from the website: `Requested from website`.
- Settings device-only sections: `On phone only` pill. Health note: `Set on the phone`.
- Account switch dialog web text: title "Switch operator account?"; body "Signing in as another account signs out this browser. Your phone keeps its local data and your operator account. Finish any pending recharge first."; confirm "Sign out and continue"; cancel "Cancel".
- Sign-out dialog on web: same layout and work warnings from the device report, button "Sign out".
- Account screen devices card: no "Register this phone"; show one info line "Register phones in the app" in the same style as the app note.
- Settings footer: "casri data amtel", "Version <web version>".
- Login note: keep the existing control note "Website control sends commands to your phone. The phone executes them." in the same note style, placed under the sign-in button like today's site, because it explains the one real difference.

## 12. Implementation plan and files

Work in `control-web/` only, plus the shared backend in `admin-web/` for new routes and migrations. Do not change the Android UI.

### Phase 1 — Shell and theme

- Add route structure: `/sign-in`, `/change-password`, `/dashboard`, `/unknown`, `/customers`, `/customers/new`, `/customers/[id]/edit`, `/transactions`, `/settings`, `/account`, `/debt`.
- Replace `src/app/page.tsx` with a route layout. Add `src/app/(app)/layout.tsx` with `CasriScaffold` (header slot, content column, bottom nav) and `src/app/(auth)/layout.tsx` for sign-in and password screens.
- Add `src/app/globals.css` tokens from Section 7 (light and dark), and shared components in `src/components/casri/`: `CasriScreenHeader`, `CasriCard`, `CasriButton`, `CasriSearchField`, `CasriSegmentedControl`, `CasriChip`, `CasriListRow`, `CasriSheet`, `CasriDialog`, `CasriBanner`, `CasriEmptyState`, `CasriStatusPill`, `CasriSwitchRow`, `CasriBottomNav`, `CasriAvatar`, `BalanceHero`, `CustomerCard`, `TransactionRow`, `NumberActions`, `Formatters`.
- Add nav state and remembered tab with `localStorage` (same rule as `LastTabStore`), and tab-reselect scroll-to-top.
- Keep all existing API routes in `src/app/api/`; do not rename them.

### Phase 2 — Read screens

- Build `/dashboard`, `/unknown`, `/customers` (both tabs), `/transactions`, `/debt` with real data and the app's empty/loading/error states.
- Add server endpoints where data is missing (Section 9.2) and the device status snapshot.
- Build sheets and dialogs from Section 6 as shared components.

### Phase 3 — Write flows through commands

- Add command creation UI for customer add/edit/delete, ignore/dismiss/restore, ignored numbers, debt actions, settings, sync, resync, backup, top up, retry/approve, dismiss.
- Add the device status and account settings migration and routes.
- Add the "Pending on phone" state on every action, with Cancel for pending commands.

### Phase 4 — Settings, Account, Add/Edit forms

- Build `/settings` with all eleven sections and the device-only/status/account tags.
- Build `/account` with all states and the device list plus command-device choice.
- Build `/customers/new` and `/customers/[id]/edit` with full validation parity.

### Phase 5 — Polish and parity check

- Copy remaining strings from `strings.xml` and compare each screen against the app checklist (Section 13).
- Add reduced-motion handling, keyboard and screen-reader labels (`aria-label`, focus order, focus trap in modals), touch targets of 48px.
- Run a visual side-by-side check on a phone-sized viewport (390px) and a desktop viewport.

## 13. Acceptance checklist

- [ ] Bottom bar shows Dashboard, Unknown, Customers, Transactions, Settings in that order, with the same icons, labels and selected colours.
- [ ] Account and Debt open as pushed screens with back and no bottom bar.
- [ ] Every screen in Section 5 exists at its route and matches the app layout and copy.
- [ ] Every dialog and sheet in Section 6 exists with the same buttons and order.
- [ ] All colours, type sizes, spacing, radii, button heights, and motion values match Section 7.
- [ ] Light and dark theme both work; System follows the OS or browser.
- [ ] Money format, dates, and relative times match `Formatters.kt`.
- [ ] Empty, loading, error, offline and needs-attention states match the app text.
- [ ] Every mutating action uses the command queue and shows a pending state until the phone acks.
- [ ] Money actions always target one device, expire in 20 minutes, require confirmation, and can be cancelled before pickup.
- [ ] Phone-only items show the Section 8 replacement and never look broken.
- [ ] No raw SMS, PIN, or SIM ID appears anywhere in the website or its API responses.
- [ ] Browser back, refresh, deep links, and tab reselect behave like Android back, rotation, and tab reselect.
- [ ] Phone-width viewport and desktop viewport both look like the app column.

## 14. Test plan

- Component tests for shared web components: button variants, chips, sheet/dialog focus trap, bottom nav order, status pills.
- Route rendering tests per screen with mock data for each state: loading, empty, error, populated, offline, needs-attention.
- Text parity test: extract visible labels from each web screen and compare against a checked list generated from `strings.xml` where the text is shared.
- Token test: assert the CSS variables equal the values in Section 7.
- Command flow tests: each action calls the right command type with the right target and payload, and shows the pending state until an ack is returned.
- Auth and isolation tests for every new route: signed-out redirect, account isolation, revoked device, forced password change.
- Manual check with one authorized test account and one test phone: open each screen on web and on the app side by side at phone width; confirm the same layout; confirm a setting command, customer edit, unknown-payment ignore, and a test-mode recharge request move through "Pending on phone" to the phone's result.
- Never send real USSD during tests. Use the existing simulated test data.

## 15. Open items

- None for the plan itself. Confirm the following before Phase 3 starts: exact device status snapshot field list, and whether debt events already sync to the backend today.
- No website alerts, now or later: no push notifications, no browser notifications, no event pop-ups, no toasts and no badges. Do not add command pickup alerts.
- Real-time channel choice (SSE, WebSocket, or polling interval) is a Phase 2 implementation choice and does not change the interface.
