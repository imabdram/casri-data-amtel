# USSD Flow

The end-to-end SMS, customer, review, queue, and confirmation logic is documented in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md). This page focuses on constructing and dispatching USSD requests.

## Prefixes

| Plan | Prefix |
|------|--------|
| BULAAL | `918` |
| BULAAL_LITE | `919` |
| TANAAD_ZONE_1 | `914` |
| TANAAD_ZONE_2 | `970` |

## Amount Formatting

1. Whole numbers → integer string (`1.0` → `1`, `10.0` → `10`).
2. Decimals `< 1.0` → strip trailing zeros, remove `.` (`0.1` → `01`, `0.25` → `025`, `0.50` → `05`).
3. Decimals `> 1.0` → strip trailing zeros, replace `.` with `*` (`2.5` → `2*5`, `5.5` → `5*5`).

## USSD String

With PIN: `*<prefix>*<rechargeNumber>*<formattedAmount>*<pin>#`
Without PIN: `*<prefix>*<rechargeNumber>*<formattedAmount>#`

Example: BULAAL `$2.5` with PIN `1234` → `*918*717277574*2*5*1234#`.

### Bulaal Lite exceptions

`BULAAL_LITE` (`*919#`) has two exception amounts that are not available on `*919#`; `BundleDefaults.effectivePlan(plan, amount)` overrides the prefix while keeping the customer's stored plan as `BULAAL_LITE`:

| Customer plan | Amount | Effective prefix | Example with PIN `1234` |
|---------------|--------|------------------|-------------------------|
| BULAAL_LITE | $0.25 | `918` (BULAAL Zone 1) | `*918*717277574*025*1234#` |
| BULAAL_LITE | $0.10 | `970` (TANAAD_ZONE_2) | `*970*717277574*01*1234#` |

`UssdFormatter` applies this mapping when building the exact dispatch code, the PIN-masked stored code, and display masking, so automatic payments, manual recharges, and retries all use the same exception codes.

The exact string is assembled at dispatch using the current Amtel PIN. Stored transaction records keep only a PIN-masked template such as `*918*717277574*2*5*PIN#` (or the no-PIN form), so the PIN is not persisted in transaction rows.

## Execution Workflow

Before dispatch, `UssdQueueManager` requires a selected Amtel SIM and a disabled “Amtel SIM is not on this device” flag. A missing selection and an explicitly unavailable SIM are separate Settings states, but both prevent any USSD/phone call and mark the transaction failed with a reason instead of falling through to Android's default SIM. It also pauses via `awaitCallEnded` while any phone call is active (re-checking status, master switch, and SIM readiness without failing after 60 seconds), waits a 2-second settle delay once the call ends, and never sends USSD while a call is active. Recharges never leave this phone; there is no forwarding to another device.

1. `ProcessIncomingSmsUseCase` inserts a `QUEUED` transaction and enqueues `RechargeRequest`.
2. `UssdQueueManager` consumes from a FIFO `Channel`, deduplicates in-flight transaction IDs, atomically claims `QUEUED -> SENDING` (`markSendingIfQueued`), reads the current PIN, rebuilds the exact USSD code, and updates the transaction's stored code to its PIN-masked form. Right before dispatch, it re-checks that the row is still `SENDING` so a confirmation SMS arriving during the overlay countdown or call wait cancels the send.
3. If enabled (default), before dialing `RechargeOverlayService` shows customer name, Amtel recharge number, amount, and PIN-masked USSD code with a countdown (10 seconds by default; Settings → Overlay countdown offers 0, 5 or 10 seconds, and 0 skips the overlay). Cancel changes the transaction to `DISMISSED`. If the overlay is enabled but permission is missing, the request fails; disabling the overlay avoids that permission requirement.
4. If PIN is set:
   - `TelephonyManager.createForSubscriptionId(amtelSubId).sendUssdRequest(ussdCode, callback, handler)`
   - `onReceiveUssdResponse` is classified: a completed response → `SENT`; a menu or prompt → `UNCERTAIN`; rejection text → `FAILED` (or `UNCERTAIN` if a call is active).
   - `onReceiveUssdResponseFailed` → `UNCERTAIN` with the failure code (or `CallInterrupted` if a call is active), because the request reached the network and money may have moved.
   - If a call starts during a silent USSD request, `AndroidUssdDispatcher` waits up to 10 seconds for a late carrier reply before mapping it to `UssdDispatchException.CallInterrupted`. `UssdQueueManager` then waits for the call to end plus a 2-second settle delay; if a confirmation SMS already arrived it stays `CONFIRMED`. Otherwise, with **Auto-retry after interrupted call** in **Settings → Recharge timing** **off** (default), it marks `UNCERTAIN` ("Check balance") and releases the queue. When **on**, it retries once automatically after the call ends.
   - Late callbacks and overlay dismissals are guarded (`markSent`, `updateStatusIfInFlight`) so they never overwrite `CONFIRMED` or `DISMISSED`.
   - No callback within 30 seconds → `UNCERTAIN` with a timeout message.
5. If PIN is empty:
   - `Intent.ACTION_CALL` with `tel:` URI and `TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE` targeting the Amtel SIM.
6. Wait `ussdDelayMs` (default 6000 ms) before the next queued item.
7. If no `913` confirmation SMS arrives within 60 seconds, the transaction becomes `UNCERTAIN` with "Confirmation timeout…".
8. A normal `913` SMS updates `latestEvcBalance`, records a unique sale event, and marks the most recent matching `SENT`/`SENDING`/`UNCERTAIN` transaction `CONFIRMED`. If none matches, a recent failed or uncertain transaction can still be reconciled; otherwise the confirmation is stored as an external recharge. A reversal is recorded as a negative sales event, does not update EVC balance, and does not confirm a transaction.

`UNCERTAIN` is intentionally not a one-tap retry: the USSD may already have recharged, so the user must check the Amtel balance first. Details offers an explicit "Retry anyway" after that warning. All manual retries go through atomic `claimForRetry` (allowing only `FAILED`, `UNCERTAIN`, or `MANUAL_REVIEW` rows), and Transaction details observes the selected row live (`observeById`) so the Retry button disappears as soon as a late confirmation arrives.

## USSD dialog confirmation

The phone app shows a USSD response dialog for interactive USSD. Some devices also show it for silent USSD. The optional `UssdDialogAccessibilityService` (an Android accessibility service the user enables in system Settings → Accessibility) reads that dialog while a recharge is armed, before it clicks **OK**:

1. `UssdQueueManager` arms the transaction ID right before dispatch and disarms it when processing ends.
2. The service collects the dialog text and sends it to `UssdDialogConfirmer`. It ignores every event while unarmed and ignores this app's own windows.
3. `UssdDialogClassifier` treats only explicit success text as `SUCCESS`. Menus and input prompts become `PROMPT`. Error text becomes `FAILURE`. Unclear text stays unknown and is ignored, so the normal SMS confirmation still decides.
4. On `SUCCESS`, the row becomes `CONFIRMED` with `amtelConfirmationRef = 'USSD_DIALOG'` (only from `SENDING`, `SENT`, or `UNCERTAIN`). The service then clicks **OK** to close the dialog. On `FAILURE` it marks the row `FAILED` and alerts, or `UNCERTAIN` when a call is active. On `PROMPT` it marks `UNCERTAIN` and alerts.
5. When the 913 SMS arrives later, `ProcessIncomingSmsUseCase` finds the dialog-confirmed row by number and amount inside the 24-hour reconciliation window and replaces the `USSD_DIALOG` reference with the real reference. It does not create a duplicate external recharge.
6. Interactive `ACTION_CALL` dispatch waits up to 20 seconds for the dialog when the service is enabled. If no dialog appears, or the service is off, dispatch falls back to the existing `SENT` plus 60-second SMS confirmation path.

## Call interruptions and duplicate protection (all cases)

- A call is already active before the item is processed: the queue waits until the call ends, re-checking status, master switch, and SIM readiness, then waits a 2-second settle delay. No USSD is sent during a call.
- A call starts during the overlay countdown: the same call wait runs after the countdown. A confirmation that arrives during the wait cancels the send.
- A call starts just before silent USSD submission: dispatch returns `CallInterrupted(maybeSent = false)`. The queue retries after the call without using its one post-call retry.
- A call starts during a silent USSD session: dispatch waits 10 seconds for a late carrier reply, then returns `CallInterrupted(maybeSent = true)`. The queue waits for the call to end and settle. If a confirmation SMS or dialog confirmation already changed the row, it does not retry or alert. Otherwise it marks `UNCERTAIN` ("Check the Amtel balance") unless **Auto-retry after interrupted call** is on, then it retries once.
- A call is active when a USSD error callback returns: treated as `CallInterrupted(maybeSent = true)`, not as a definite rejection.
- A call starts while an interactive USSD dialog is open: no dialog result arrives. Dispatch times out with a call active and returns `CallInterrupted(maybeSent = true)`, so the row becomes `UNCERTAIN`.
- A call arrives while waiting for the 913 SMS: SMS and dialog readers still work. A confirmation cancels any pending retry or alert, and a late callback never overwrites `CONFIRMED` or `DISMISSED`.
- Duplicate guards: atomic `QUEUED → SENDING` claim, an in-flight ID set, a status re-check right before dispatch, guarded `markSent` and status updates that never overwrite `CONFIRMED`/`DISMISSED`, `claimForRetry` only for `FAILED`/`UNCERTAIN`/`MANUAL_REVIEW`, late 913 reconciliation for pending, dialog-confirmed, or recent failed/uncertain rows instead of a new external recharge, and already-confirmed rows ignore late dialog success or failure.
- Late SMS: the 60-second timeout moves `SENT` to `UNCERTAIN`. A later matching 913 still confirms a pending, dialog-confirmed, or recent failed/uncertain row. Reversal SMS never confirms and does not change the balance.
- Process death: startup recovery marks `SENDING` as `UNCERTAIN`, reloads `QUEUED`, and reschedules `SENT` confirmation timeouts.
- Note: retrying a `maybeSent` interrupted USSD can still duplicate if the first request succeeded and its SMS is late. A dialog confirmation or 913 SMS that arrives before the retry cancels it. Keep the default **Auto-retry after interrupted call** OFF when the operator cannot check the Amtel balance.

## Locked screen and background operation

- Android may delay background work to save battery, and manufacturer power management can be stricter than stock Android. Exempting the app from battery optimization helps the foreground service and boot restart run, but it is **not a guarantee** that every recharge is processed while the phone is locked.
- The app never disables battery optimization itself. Onboarding and **Settings → Permissions & background → Background operation** show the current exemption status and open Android's own battery screen. If that screen cannot be opened, both show manual instructions (Android Settings → Apps → casri data amtel → Battery → Unrestricted).
- Silent USSD (a PIN is configured) may work while the phone is locked. Interactive USSD prompts (no PIN configured, or a carrier prompt) can require unlocking and user input, so they cannot be completed on a locked screen by the app.
- A recharge is not successful until the app receives the expected confirmation SMS. `SENT` only means the USSD request was submitted; the 60-second confirmation timeout still applies and turns it into `UNCERTAIN`.
- The app does not bypass the lock screen, keep the display awake, or weaken device security for this. Exemption status is only one input to automation readiness; it never makes automation "ready" by itself.

## Safety and device edge cases

- `SmsBroadcastReceiver` joins every PDU from a multipart SMS before parsing; this is required for long SAHAL messages.
- A configured PIN uses silent USSD on the selected subscription. An empty PIN uses interactive `ACTION_CALL` and attaches the selected SIM's `EXTRA_PHONE_ACCOUNT_HANDLE` so the operator can enter the PIN.
- The foreground service is declared with Android 14 `specialUse` metadata and is restarted after boot only when the Master Switch is enabled.
- Manual recharge from Customers uses the same FIFO queue and confirmation workflow as an SMS-triggered recharge.
- No real-money USSD command is generated automatically by documentation or testing tools; the operator must approve manual review items.

Normal confirmations update EVC balance and record sales; reversal confirmations only record a negative sales event. A recent failed or uncertain transaction can be reconciled by a late matching confirmation. See [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#amtel-confirmations-external-activity-and-sales).
