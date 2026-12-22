# Removed code inventory

All paths are relative to the repository root. "Removed" means deleted or edited out on
2026-12-22; the parent commit in git still contains the original code.

## Deleted files

| File | What it did |
|------|-------------|
| `app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeCoordinator.kt` | Ran on the target phone while the foreground service was active (poll every 60 s). Listed pending requests, waited until the referenced transaction had synced to at least the requester's `expectedUpdatedAt`, claimed a request atomically, validated it locally with `RemoteRechargePolicy`, set the transaction to `QUEUED`, enqueued USSD with `requireOverlay = true`, reported accepted/rejected, and settled a `CLAIMED` request left by process death from local state. |
| `app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeForwarderImpl.kt` | Ran on the source phone. `prefersAnotherDevice()` read `cdar_preferred_recharge_device_id`; `forward()` listed registered devices, selected the preferred one (or the most recently seen Amtel-ready one), and created a recharge request with a random idempotency key. |
| `app/src/main/java/com/amtel/autorecharge/domain/usecase/RemoteRechargeForwarder.kt` | Interface: `prefersAnotherDevice(): Boolean`, `forward(transaction): Boolean`. |
| `app/src/main/java/com/amtel/autorecharge/domain/usecase/RemoteRechargePolicy.kt` | Local eligibility for a request: only `FAILED`, `MANUAL_REVIEW` or `INVALID_AMOUNT` with `amount > 0` may be queued. |
| `app/src/test/java/com/amtel/autorecharge/domain/usecase/RemoteRechargePolicyTest.kt` | Covered the retryable statuses, terminal statuses and non-positive amounts. |

## Edited files

### Queue and service

- `service/UssdQueueManager.kt`
  - Removed the `remoteForwarder` constructor parameter, the `NoopRemoteRechargeForwarder`
    default object and the Hilt constructor argument.
  - Removed `tryForward(request)`: it marked the transaction `FAILED` with
    "Amtel SIM unavailable. Trying another phone.", forwarded it, then set
    "Sent to another phone for recharge." and posted a "Recharge forwarded" alert.
  - Removed the two forwarding branches: when a preferred other phone was configured, and
    when the Amtel SIM was missing. A missing SIM now always marks the transaction failed
    with the readiness reason.
  - Removed the `RechargeRequest.requireOverlay` use for the overlay decision.
- `service/AutoRechargeForegroundService.kt`
  - Removed the `RemoteRechargeCoordinator` injection, the 60-second polling job
    (`REMOTE_POLL_INTERVAL_MS`), the coroutine scope and its cancellation in `onDestroy`.
    The service still exists to host the queue and foreground notification.
- `di/RepositoryModule.kt` - removed the
  `RemoteRechargeForwarder -> RemoteRechargeForwarderImpl` binding.

### Online API client

- `data/online/OnlineAuthRepository.kt`
  - Removed the `RemoteRechargeRequest` data class and these methods:
    `requestRemoteRecharge`, `remoteRechargeStatus`, `cancelRemoteRecharge`,
    `pendingRemoteRecharges`, `claimRemoteRecharge`, `reportRemoteRecharge`, and the
    private `JSONObject.toRemoteRechargeRequest()` mapper.
  - **Kept:** `OnlineDevice`, `OnlineDeviceList`, `listDevices()` (Account -> Devices),
    `revokeDevice()`, sign-in/session/device registration, and the device readiness flags.

### Settings and models

- `data/local/SettingsDataStore.kt` - removed the
  `cdar_preferred_recharge_device_id` key, its `Flow` and `setPreferredRechargeDeviceId()`.
  The stored value on an existing phone is left in place and ignored.
- `domain/usecase/PinPrivacySeams.kt` - removed `preferredRechargeDeviceId` from
  `RechargeSettings`.
- `domain/model/RechargeRequest.kt` - removed `requireOverlay` (it existed only so a remote
  request could force the cancel overlay).

### Account UI

- `presentation/account/AccountViewModel.kt` - removed the preference flow collection, the
  `setPreferredRechargeDevice()` action, the `preferredRechargeDeviceId` state field and the
  reset on account switch.
- `presentation/account/AccountScreen.kt` - removed the "Recharges are sent by" chooser
  (Automatic / another phone) and the private `RechargePhoneChoice` composable. The device
  list, current-device badge and remove action are unchanged.
- `res/values/strings.xml` - removed `account_recharge_phone_title`,
  `account_recharge_phone_automatic`, `account_recharge_phone_automatic_detail`,
  `account_recharge_phone_ready`, `account_recharge_phone_not_ready`,
  `account_recharge_phone_note`.

### Transactions UI

- `presentation/transactions/TransactionsViewModel.kt` - removed the remote-recharge state
  (`remoteRechargeFor`, devices, loading, request id, status, message), the actions
  `startRemoteRecharge`, `sendRemoteRecharge`, `watchRemoteRecharge`, `cancelRemoteRecharge`,
  `closeRemoteRecharge`, the status polling job, the `amtelSimReady` observer and the
  `OnlineAuthRepository` / `SettingsDataStore` constructor dependencies.
- `presentation/transactions/TransactionsScreen.kt` - removed the "Recharge on another
  phone" dialog, both "Recharge on another phone" buttons (FAILED and MANUAL_REVIEW), and
  the `showRemoteRecharge` / `onRemoteRecharge` parameters.

### Tests and fakes

- `service/UssdQueueManagerPinChangeTest.kt` - removed the
  `preferred other phone forwards before local dispatch` test, its `RecordingForwarder`
  fake and the `preferredRechargeDeviceId` setting override.
- `testing/PinPrivacyFakes.kt` - removed the `preferredRechargeDeviceId` property from the
  fake `RechargeSettings`.

## Not removed

- Device sign-in/registration on unlimited phones and the Account -> Devices management.
- The sync outbox, cursor, server event store, pull/apply path and JSON backup.
- The local recharge queue, overlay, confirmation matching and transaction states.
- The server recharge-request route and table (see `04_BACKEND_AND_DATA.md`).
