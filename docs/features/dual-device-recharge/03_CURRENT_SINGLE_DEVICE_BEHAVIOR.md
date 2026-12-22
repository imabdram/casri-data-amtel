# Current single-device behavior

After 2026-12-22 the app runs all recharge work on one phone: the phone that holds the
Amtel card and receives the payment SMS (SAHAL, EVCPLUS, ZAAD or MYCASH).

## Receiving a payment

1. The SMS receiver checks the sender against the configured provider IDs and parses it.
2. The customer is matched by payment number (or the payment becomes an Unknown Payment).
3. The transaction is validated (bundle amount, duplicate/recent-manual-recharge checks,
   external recharge reconciliation).
4. A valid transaction is inserted as `QUEUED` and handed to `UssdQueueManager`.

## Sending the recharge

- `UssdQueueManager` requires a selected Amtel SIM, the "Amtel SIM is not on this device"
  flag disabled, and the master switch on.
- If the SIM is missing or unavailable, the transaction is marked `FAILED` with the reason
  and a notification. Nothing is forwarded to another phone.
- Otherwise the queue rebuilds the USSD code from the current PIN, shows the cancel
  overlay when enabled, dispatches the USSD, marks the transaction `SENT` and waits for the
  913 confirmation (60 s timeout).
- A failed or manual-review transaction can be retried or approved on this phone. There is
  no "Recharge on another phone" action anymore.

## Devices, sync and backup (unchanged)

- Unlimited phones can sign in to the same account and are listed in Account -> Devices.
- Customers, transactions, unknown payments, ignored numbers, external recharges and
  Amtel sale/reversal events sync through the server outbox/cursor, so a second phone is
  an online backup and a read-only history view.
- Recharge work is **not** transferred between phones. A second phone without an Amtel SIM
  can see history but cannot send a recharge for another phone.
- Signing out keeps local data; switching accounts requires confirmation and clears the
  previous account's local business records.

## Operator-visible differences

- Account no longer shows "Recharges are sent by".
- A transaction sheet no longer offers "Recharge on another phone".
- The foreground service no longer polls for remote requests.
- A phone with no Amtel SIM marks recharges failed instead of handing them off.
