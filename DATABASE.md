# Database

Room database version **1**, schema exported to `app/schemas`.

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
| status | TransactionStatus | QUEUED, SENDING, SENT, CONFIRMED, FAILED, INVALID_AMOUNT, DISMISSED |
| amtelConfirmationRef | String? | From 913 SMS |
| errorMessage | String? | Failure reason |
| rawSms | String | Full SMS text |
| timestamp | Long | Epoch millis, indexed |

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

## `ignored_numbers`

| Column | Type | Notes |
|--------|------|-------|
| normalizedNumber | String | Primary key |
| senderName | String | Last seen sender name |
| ignoredAt | Long | Epoch millis |

## Type Converters

`PlanType` and `TransactionStatus` are stored as strings via `Converters.kt`.
