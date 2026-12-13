# USSD Flow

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

## Execution Workflow

1. `ProcessIncomingSmsUseCase` inserts a `QUEUED` transaction and enqueues `RechargeRequest`.
2. `UssdQueueManager` consumes from a FIFO `Channel`.
3. Before dialing, `RechargeOverlayService` shows customer name, payment number, USSD code, and a 5-second countdown. Cancel aborts the queue item.
4. If PIN is set:
   - `TelephonyManager.createForSubscriptionId(amtelSubId).sendUssdRequest(ussdCode, callback, handler)`
   - `onReceiveUssdResponse` → transaction `SENT`
   - `onReceiveUssdResponseFailed` → transaction `FAILED` with failure code
5. If PIN is empty:
   - `Intent.ACTION_CALL` with `tel:` URI and `TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE` targeting the Amtel SIM.
6. Wait `ussdDelayMs` (default 6000 ms) before the next queued item.
7. If no `913` confirmation SMS arrives within 60 seconds, the transaction is marked `FAILED` with "Confirmation timeout".
8. When a `913` SMS arrives, `AmtelConfirmParser` extracts the ref/amount/rechargeNumber/newEvcBalance, updates `latestEvcBalance`, and marks the most recent matching `SENT`/`SENDING` transaction `CONFIRMED`.

## Safety and device edge cases

- `SmsBroadcastReceiver` joins every PDU from a multipart SMS before parsing; this is required for long SAHAL messages.
- A configured PIN uses silent USSD on the selected subscription. An empty PIN uses interactive `ACTION_CALL` and attaches the selected SIM's `EXTRA_PHONE_ACCOUNT_HANDLE` so the operator can enter the PIN.
- The foreground service is declared with Android 14 `specialUse` metadata and is restarted after boot only when the Master Switch is enabled.
- Manual recharge from Customers uses the same FIFO queue and confirmation workflow as an SMS-triggered recharge.
- No real-money USSD command is generated automatically by documentation or testing tools; the operator must approve manual review items.
