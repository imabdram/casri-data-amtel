# Database

Room database version **6**, schema exported to `app/schemas`.

For how the app reads and writes these records, handles duplicate SMS and external recharge review, and scopes backups, see [IMPLEMENTED_LOGIC.md](IMPLEMENTED_LOGIC.md).

## `bundle_options`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| plan | PlanType | Bundle plan |
| amount | Double | Exact amount accepted by automatic payment validation |
| label | String | User-facing bundle label |
| isEnabled | Boolean | Disabled options are not accepted or offered |

The `(plan, amount)` pair is unique. Defaults are inserted only when this table is empty; see `BundleDefaults` and the bundle list in `REQUIREMENTS.md`.

## `customers`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| name | String | Display name |
| payingNumber | String | Primary payer number, indexed |
| payingNumber2 | String? | Secondary payer number, indexed |
| rechargeNumber | String | Amtel number to recharge, indexed |
| plan | PlanType | BULAAL, BULAAL_LITE, TANAAD_ZONE_1, TANAAD_ZONE_2 |
| isEnabled | Boolean | Default true; false ignores incoming payments |
| createdAt | Long | Epoch millis |

## `transactions`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| uniqueKey | String | Unique index, deduplication key |
| provider | String | SAHAL, MYCASH, EVC, MANUAL, etc. |
| customerId | Long? | Linked customer |
| customerName | String | Denormalized for speed |
| payingNumber | String | Normalized payer number |
| rechargeNumber | String | Amtel number |
| amount | Double | Payment amount |
| plan | PlanType | Plan used |
| ussdCode | String | Exact USSD string dialed |
| status | TransactionStatus | QUEUED, SENDING, SENT, CONFIRMED, FAILED, INVALID_AMOUNT, MANUAL_REVIEW, DISMISSED |
| amtelConfirmationRef | String? | From 913 SMS |
| errorMessage | String? | Failure reason |
| rawSms | String | Full SMS text |
| timestamp | Long | Epoch millis, indexed |
| providerEventTimestamp | Long? | Timestamp stated by the provider, when available |
| receivedAt | Long | Phone receive time |
| fingerprint | String | Normalized provider/payment fingerprint, indexed |

## `unknown_payments`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| uniqueKey | String | Unique index |
| provider | String | Payment provider |
| senderName | String | Extracted sender name |
| payingNumber | String | Normalized payer number |
| amount | Double | Payment amount |
| rawSms | String | Full SMS text |
| isDismissed | Boolean | Default false, indexed |
| timestamp | Long | Epoch millis |
| providerEventTimestamp | Long? | Timestamp stated by the provider, when available |
| receivedAt | Long | Phone receive time |
| fingerprint | String | Normalized provider/payment fingerprint, indexed |

## `ignored_numbers`

| Column | Type | Notes |
|--------|------|-------|
| normalizedNumber | String | Primary key |
| senderName | String | Last seen sender name |
| ignoredAt | Long | Epoch millis |

## `external_recharges`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| confirmationRef | String | Unique 913 confirmation reference |
| rechargeNumber | String | Amtel number from the confirmation |
| amount | Double | External recharge amount |
| newEvcBalance | Double | Balance reported by the confirmation |
| timestamp | Long | When the confirmation was received |
| providerEventTimestamp | Long? | Timestamp stated by the 913 provider message, when available |
| receivedAt | Long | Phone receive time |

Unmatched 913 confirmations are recorded here. A later matching payment within the configured review window becomes `MANUAL_REVIEW` and is never automatically sent. Provider event time and phone receive time are stored separately.

## `amtel_sales_events`

| Column | Type | Notes |
|--------|------|-------|
| id | Long | Primary key, auto-generated |
| eventRef | String | Unique 913 sale or reversal transaction ID |
| reversedRef | String? | Original transaction ID for a reversal |
| rechargeNumber | String? | Amtel number for a normal sale; absent in reversal SMS |
| amount | Double | Sale/reversal amount |
| isReversal | Boolean | Reversal contributes a negative amount |
| timestamp | Long | Provider event time, or SMS receive time |
| providerEventTimestamp | Long? | Timestamp stated by the 913 SMS |
| receivedAt | Long | Phone receive time |

Every parsed 913 sale and reversal is recorded once by `eventRef`. Dashboard sales today sums normal events and subtracts reversal events, so a duplicated SMS cannot double-count a sale.

Version 6 adds `amtel_sales_events` and its unique event-reference/date indexes. Version 5 adds compound indexes for transaction status/date and reconciliation lookups, plus compound indexes for active unknown payments and external recharge number/date queries. Version 4 adds provider event timestamps, receive timestamps, and normalized payment fingerprints to transactions and unknown payments. Version 3 added `external_recharges`.

Transaction history uses a lightweight projection and Paging 3; raw SMS text is not loaded for list rows. Full transaction entities remain available for validation, retry, confirmation, and audit operations.

## Type Converters

`PlanType` and `TransactionStatus` are stored as strings via `Converters.kt`.
