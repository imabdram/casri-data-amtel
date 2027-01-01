# Modern UI design plan — casri data amtel

This is a visual design plan. Current app behavior is documented in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md); a design recommendation should not be treated as implemented unless the code or implementation audit confirms it.

Status note — 2026-12-14: The shared full-screen Add Customer form, fixed action bar, grouped Zone 2/Zone 1 plan choices, explicit plan selection, optional second payer field, and shared Unknown Payments entry flow are implemented. The animation recommendations below remain design proposals; they are not claims about shipped transitions. Current implementation and verification status are in `IMPLEMENTED_LOGIC.md` and `TASKS.md`.

## Goal

Make the current app feel like a polished, modern native Android product: clean, colorful, confident, and easy to understand. The visual language should communicate trust because the app handles customer information, payments, and recharge actions.

The design must remain fast on mid-range Samsung devices and must not hide or weaken transaction validation, duplicate-recharge protection, or recharge confirmation.

## Design direction

Use a calm financial-dashboard style with:

- soft tinted surfaces instead of flat gray screens;
- one strong Amtel-inspired primary color with blue/teal support colors;
- rounded cards with restrained elevation;
- clear typography and generous spacing;
- compact status pills and meaningful icons;
- large, obvious primary actions;
- short purposeful animations rather than constant motion.

Avoid:

- dense 2008-style forms;
- long rows of unrelated buttons;
- tiny text-only actions for important tasks;
- excessive gradients, neon colors, or decorative animations;
- technical permission names shown to ordinary users;
- animations that delay a recharge or obscure a status change.

## App shell

### Bottom navigation

Keep the current primary destinations:

1. Dashboard
2. Customers
3. Transactions
4. Settings

Use a Material 3 NavigationBar with a selected pill indicator, consistent icons, and short labels. The selected destination should be obvious in light and dark themes. Automation remains a background capability and should be represented by a clear Dashboard status card, not a primary tab.

### Top bars

- Use a consistent TopAppBar height and title style.
- Keep titles short and sentence-cased.
- Put one primary action in the top bar only when it is genuinely global.
- Avoid placing tab controls inside TopAppBar action space.
- Use a full-width tab row below the bar for Customers/Ignored.

## Color system

Define semantic colors in the theme rather than hard-coding colors in screens.

Suggested palette:

- Primary: deep blue or teal for trust and key actions.
- Secondary: bright cyan/teal for active automation and positive progress.
- Success: green for confirmed recharge.
- Warning: amber for pending/manual review.
- Error: red for failed or invalid transactions.
- Neutral surfaces: blue-gray tinted backgrounds and cards.

Every status color must also have text or an icon. Never communicate status by color alone.

The balance hero can use a subtle primary-to-secondary gradient, but ordinary cards should use solid tinted surfaces for readability and lower rendering cost.

## Typography

- Use Material 3 typography consistently.
- Screen titles: clear headline/title style.
- Section titles: medium-weight, not all caps.
- Body text: readable contrast and at least comfortable default size.
- Supporting text: short and explanatory, never the only place a critical action is explained.
- Currency, dates, customer names, and phone numbers should have predictable visual hierarchy.

Fix all visible encoding artifacts such as `Â·` and `â€”` before release.

## Dashboard

The Dashboard should answer three questions immediately:

1. Is automatic recharge ready?
2. What is the current balance?
3. What needs attention today?

Recommended layout:

- Header with app identity and a clearly labeled **Automatic recharge** switch.
- Large balance hero with last-updated context.
- Three compact metric cards: Today, Pending, Failed.
- A status card showing SMS listener, SIM, and queue state.
- A responsive two-column Quick Actions grid: Customers, Transactions, Unknown payments.
- A recent activity preview with a link to full history.

Use skeleton or shimmer only for short database-loading states. Keep the first content visible quickly.

## Customers

### Customer list

- Prominent **Add new customer** button, preferably a FloatingActionButton with an accessible label or a full-width primary button when the list is empty.
- Search field with a search icon, clear action, and helpful placeholder.
- Customer cards should show name, Amtel number, plan, enabled state, and one concise secondary line.
- Move Edit, Recharge, and Delete into a clear overflow menu or an action sheet to reduce visual noise.
- Use a colored enabled/paused status indicator with text.

### Add Customer form

Use a focused, scrollable dialog or dedicated form screen—not a crowded menu-style sheet.

Fields:

- Name — required.
- Payment number — required, with plain-language helper text.
- **Add another payment number** — unchecked by default; reveal the second field only when selected.
- Amtel recharge number — required.
- Plan — use the implemented grouped choice cards (Zone 2 first, then Zone 1), show plan name and USSD code, and require explicit selection for a new customer; do not silently preselect a plan.

Actions:

- Primary: **Save customer**.
- Optional unchecked control: **Recharge after saving**.
- If selected, show a separate confirmation step with customer, number, plan, and amount.
- Cancel/close must be easy to find and must not accidentally save.

## Transactions

- Use filter chips with friendly labels: All, Confirmed, Pending, Failed.
- Use status icons plus labels, not color alone.
- Keep each row visually scannable: customer, Amtel number, amount, time, status.
- Show failure/manual-review reason inline when an action is available.
- Place Retry, Approve, Send Bundle, and Dismiss in a contextual action area.
- Add clear empty states and pagination loading indicators.

## Settings

Replace the long unstructured scroll with grouped cards or sections:

1. **Setup status** — Ready/Action needed summary.
2. **Recharge** — Master Switch, SIM, PIN, USSD delay, review window.
3. **Permissions** — SMS, phone, notifications, overlay, battery.
4. **SMS senders** — advanced sender configuration.
5. **Appearance** — theme.
6. **Backup** — export/import.

Permission rows should say `Allowed`, `Not allowed`, or `Needs attention`, explain why, and provide **Allow**, **Open settings**, or **Check again**.

## Unknown payments

- Use a clear explanation at the top: “Payments that could not be matched to a customer.”
- Make Add Customer the primary action.
- Move Dismiss and Ignore into a secondary menu.
- Explain that Ignore affects future matching behavior.
- In the Add Customer flow, keep “Recharge now” unchecked and require confirmation.

## Motion and animation

Animations should clarify state, not decorate every interaction.

Recommended:

- 150–220 ms screen content fade/slide when changing navigation destinations.
- Shared-axis or fade-through transition for primary tab content.
- Subtle card placement animation when a new customer or transaction appears.
- Animated status change from queued → sending → confirmed.
- Dialog/form transition for Add Customer and confirmations (the former bottom-sheet proposal is superseded by the full-screen form).
- Short success checkmark animation after saving, followed by stable content.
- Shimmer/skeleton only while waiting for initial data.

Avoid:

- looping animations on the Dashboard;
- long transitions before a button becomes usable;
- animated number changes that make financial values ambiguous;
- motion during USSD confirmation or countdown that competes with the Cancel action.

Respect Android “Remove animations” / reduced-motion settings where available.

## Component standards

- Minimum touch target: 48 dp.
- One primary filled button per major section.
- Consistent button height and corner radius.
- Cards use one spacing scale and one elevation strategy.
- Text buttons are reserved for low-risk actions.
- Destructive buttons use error styling and confirmation.
- Every icon-only button has a content description.
- Every text field has a label and, when needed, supporting/error text.

## Responsive and accessibility checks

Verify every screen with:

- small Samsung display;
- large font scale;
- dark theme;
- keyboard open;
- permission denied;
- empty database;
- long customer names and phone numbers;
- failed, pending, and confirmed transactions.

## Implementation sequence

1. Establish theme colors, typography, spacing, shapes, and shared button/card components.
2. Redesign the app shell and Dashboard hierarchy.
3. Redesign Add Customer and Unknown Payments flows.
4. Reorganize Settings and permission status.
5. Improve Transactions and empty/error states.
6. Add restrained transitions and status animations.
7. Run Compose/instrumentation tests, Macrobenchmarks, accessibility checks, and Samsung visual verification.

## Release quality gate

The modern UI is ready only when:

- the first screen is understandable without instructions;
- Add Customer is safe and comfortable with the keyboard open;
- Settings clearly communicates setup readiness;
- primary actions have consistent size and hierarchy;
- animations remain smooth on the Samsung test device;
- no animation hides a recharge confirmation or failure;
- validation and duplicate-recharge safeguards remain unchanged;
- all screenshots and manual findings are recorded before release.
