# SMS Formats & Parsing Rules

All trusted sender IDs are configurable in Settings and matched case-insensitively. Multipart SMS messages are concatenated before parsing. When the sender is not trusted but the body starts with a known provider header (`[SAHAL]`, `[EVCPlus]` / `[-EVCPLUS-]`, `-MYCASH-`), only the wallet balance is updated; payments and recharges still require a trusted sender.

The complete payment decision pipeline after parsing—including deduplication, master-switch behavior, customer and bundle validation, ignored numbers, and external-recharge review—is in [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md#incoming-sms-and-payment-decisions).

## SAHAL (`898`)

### Sample A — Standard
```
[SAHAL] Tix: 7667953382, Waxaad $0.5 ka heshay  XALIIMO  ABSHIR SHIRE (907938178) Tar: 12/12/26 16:56:51, Haraagaagu waa $29.86 ...
```
- Extract `Tix:` if present.
- Amount is the first `$<number>` occurrence.
- Payer name follows `ka heshay`.
- Payer number is inside parentheses; normalize `252907938178` → `907938178`.
- Balance follows `Haraagaagu waa $`.

**Duplicate key:** `SAHAL_TIX_<tix>` if present; otherwise `SAHAL_<normNumber>_<amount>_<balance>_<smsTimestampMinute>`.

### Sample B — 252 prefix
```
[SAHAL] Tix: 7650718532, Waxaad $0.25 ka heshay  SHAAFI SHOP 4845409 (252904845409) Tar: 07/12/26 13:14:50, Haraagaagu waa $0.4...
```
Same rules; normalization drops `252`.

### Sample C — Via Telesom ZAAD (no Tix)
```
[SAHAL] $0.5 ayaad kaheshay BARKHADLE CABDIRAXMAAN CABDILAAHI CAWAD(252638287926) via Telesom ZAAD, Haraagaadu waa $5.05.
```
No `Tix:`; fallback key uses number, amount, balance, and timestamp minute.

### Outgoing transfer — ignore
```
[SAHAL] Tix: 7681697197, $ 10.5 ayaad u dirtay CABDIRAXMAAN AXMED MAXAMUUD(6290450) Tar 16/12/26 19:35:28, Haraagaagu waa $0.
```
- Messages containing `u dirtay` are outgoing transfers and must be ignored.
- They must never create a payment, unknown payment, or recharge.
- Incoming messages may contain `Tar:` with seconds and line breaks; those do not change provider matching.

## MYCASH (`MYCASH`)

### Sample
```
-MYCASH- waxaad USD 1.50 ka heshay FARDOWSO CABDISHAKUUR MIRE +252717961195 Tariikhda: On 12 Dec 2026 at 05:13PM Haraagaagu waa USD7.84.
```
- Amount follows `USD ` (or `$`).
- Payer name follows `ka heshay`.
- Payer number is a 9–15 digit number with optional `+`.
- Balance follows `Haraagaagu` / `Haraagagu` (optional colon) and `USD` or `$`.
- Date/time follows `Tariikhda: On `.
- Only incoming transfers (`ka heshay` / `Ayaad ka heshay`) are accepted. Outgoing transfers (`uwareejisay`) are ignored and must not create a payment or recharge.

**Duplicate key:** `MYCASH_<normNumber>_<amount>_<dateTimeString>_<balance>`.

### Second received sample
```
-MYCASH- waxaad USD 10.00 ka heshay CABDIRAXMAAN AXMED MAXAMUD +252716290450 Tariikhda: On 16 Dec 2026 at 07:43PM Haraagaagu waa USD11.98.
```
- Amount is `USD 10.00`, payer is `CABDIRAXMAAN AXMED MAXAMUD`, number `+252716290450` normalizes to `716290450`, and balance is `USD11.98`.

### Outgoing transfer — ignore
```
-MYCASH- USD 1.50 ayaad uwareejisay FARDOWSO CABDISHAKUUR MIRE (+252717961195) Tariikhda: On 16 Dec 2026 at 06:02PM Haraagaagu waa USD6.48.
```
- `uwareejisay` / `ayaad uwareejisay` marks an outgoing transfer and must be ignored.

### Merchant payment variant
```
-MYCASH- USD <amount> ka heshay ganacsade <MERCHANT NAME> +<payer number> Tariikhda: On <date> at <time> Haraagaagu:waa USD<balance>.
```
- The merchant variant uses the same `MYCASH` parser and payment handling as the standard message.
- `ganacsade` is a merchant label and is omitted from the parsed payer name; the merchant name follows it.
- The balance parser accepts both `Haraagaagu waa USD...` and `Haraagaagu:waa USD...` punctuation.
- The amount, payer number, date/time, and balance feed the existing MYCASH duplicate key.
- Both merchant and subscriber numbers are normalized to the local phone-number form before customer matching.
- Sender names may contain hyphens or apostrophes, for example `AMAL EXPRESS LAAS-ANOOD`.

### MYCASH Amtel top-up confirmation
```text
B1RTOP261217.1256.C9KDmb Confirmed On 17 Dec 2026 at 12:56PM.You top-uped USD 5.00 to +252717102026. Service charge USD 0.00.
```
- A `B1RTOP... Confirmed ... You top-uped USD <amount>` message is a wallet top-up event, not an incoming customer payment, and must not create an Unknown Payment or recharge.
- If a previous MYCASH balance is available, the dashboard subtracts the top-up amount from it and stores the result as the latest estimated balance.
- When a MYCASH incoming-payment SMS and one or more top-up confirmations are concatenated, the incoming payment remains the payment event and the top-up amounts are subtracted from its reported balance.
- Top-up-only messages cannot establish a balance when no previous MYCASH balance exists; the dashboard keeps the balance unavailable rather than guessing.

### MYCASH statement parsing (wallet balance engine)

`domain/wallet/MycashWalletSmsParser` is the full statement parser used by the balance engine. It is separate from the payment parser above, so it can read outgoing transfers too without creating customer payments or recharges.

- Recognized: incoming transfers (`ka heshay`, `Ayaad ka heshay ganacsade`, `Received from`), outgoing transfers (`uwareejisay`, including merchant `(code), Tell No:`), deposits (`ayaa dhigatay akoon kaaga`), withdrawals (`ayaa kala baxday akoon kaaga`), salary (`Mushaar ka heshay`) and `B1RTOP... You top-uped` confirmations.
- The provider-reported balance (`Haraagaagu` / `Haraagagu`, with or without a colon) is authoritative. A calculated running total is kept only for audit and flags a discrepancy; it never replaces the reported balance on the dashboard.
- OTPs, `Code is ...`, verification messages and `subscriber/sms//...` links are noise and never move the balance.
- Dates use `On 19 Dec 2026 at 08:41PM`, interpreted as East Africa Time.
- CSV **import** uses `CsvParser` with a `timestamp` column plus either `raw_sms` or `type`+`amount` (optional `balance`, `counterparty`, `phone`, `merchant_code`). There is no MYCASH CSV export.

## EVC (`192` / `EVCPlus`)

### Sample — bare payer number and lowercase balance
```
[-EVCPLUS-] waxaad $0.49 ka heshay 0618803822, Tar: 16/12/26 07:37:41 haraagagu waa $2.54.
La soo deg App-ka WAAFI http://onelink.to/waafi
```
- Amount can follow `waxaad $<amount> ka heshay` as well as `$<amount> ayaad ka heshay`.
- Payer number can be bare after `ka heshay`; `0618803822` normalizes to `618803822`.
- Balance matching accepts `Haraagaagu` or `Haraagagu`, optional `:`, and is case-insensitive.
- If no payer name is present, the normalized payer number is used as the sender name.

### Sample
```
[EVCPlus] $0.1 ayaad ka Heshay FARDOWSA CABDIRAXMAAN MIRE (252907102026) via Sahal mfs, Haraagaagu waa $5.05.
```
- Amount follows `$` and precedes `ayaad ka` or `ka heshay`.
- Payer name follows `ka Heshay`.
- Payer number is inside parentheses or bare after `ka heshay`.
- Balance follows `Haraagaagu waa $`.

**Duplicate key:** `EVC_<normNumber>_<amount>_<dateTimeString>_<balance>`.

## Amtel Confirmation (`913`)

### Sample
```
04363400000030417874 confirmed. You sell $+0.50 of airtime to 716736063 on 12-12-2026 at 16:54:55 New EVC balance is $+11.35.
```
- `ref` = leading digits before `confirmed`.
- `amount` = value after `sell $`.
- `rechargeNumber` = value after `airtime to `.
- `newEvcBalance` = value after `New EVC balance is $`, `New CPS account balance is $`, or `Now your balance is $`.
- Action: update `latestEvcBalance` in DataStore and mark matching `SENT`/`SENDING` transaction as `CONFIRMED`.

### Airtime sale notification
```
You received Airtime from 252710000040 - mfsuser on 15/12/2026 09:59:52, TransactionID is 04366700000030524827; Amount is $+5.00 ...
```
- This is an Amtel sale notification, not a mobile-money payment.
- When received from a trusted Amtel confirmation sender, it is parsed as a sale event and uses the existing confirmation/sales reconciliation path; it does not enter Unknown Payments.
- When the message ends with `Now your balance is $+10.25` (for example after an E-voucher top-up), that value updates the stored EVC balance. A message without a balance line must not overwrite it.
- Top-up notices with `Now your balance is` are marked `isTopUp`: they update the EVC balance only and are never added to dashboard **Sales today**, recorded as a sales event, or reconciled against pending recharges. Balance-less sale notifications still count as sales.
- `amount` is the airtime amount (`Amount is $`), never the commission or the balance.
- Payment parsers explicitly reject this notification wording.

### Reversal
```
Reversal of transaction 04365800000030480368 has been successfully reversed on 14/12/2026 at 10:17:28, TransactionID is 04365800000030485298, and $+0.50 is credited to your CPS account. New CPS account balance is $+3.65.
```
- `reversedRef` = the original transaction ID after `Reversal of transaction`.
- `ref` = the new reversal transaction ID after `TransactionID is`.
- `amount` = the credited amount after `and $`.
- Reversals do not update the EVC balance or confirm a recharge; they subtract from the dashboard's sales total using the unique reversal transaction ID.
