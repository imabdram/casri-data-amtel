# Restore guide

The feature was removed in one change. Everything is still in git history.

## 1. Find the removal commit

```bash
git log --oneline --all -- app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeCoordinator.kt
```

The newest commit in that list is (or is the parent of) the removal. Use the commit
**before** removal as `<good>`:

```bash
git show <good>:app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeCoordinator.kt
```

## 2. Restore the deleted files

From the repository root, with `<good>` being the pre-removal commit:

```bash
git checkout <good> -- \
  app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeCoordinator.kt \
  app/src/main/java/com/amtel/autorecharge/data/online/RemoteRechargeForwarderImpl.kt \
  app/src/main/java/com/amtel/autorecharge/domain/usecase/RemoteRechargeForwarder.kt \
  app/src/main/java/com/amtel/autorecharge/domain/usecase/RemoteRechargePolicy.kt \
  app/src/test/java/com/amtel/autorecharge/domain/usecase/RemoteRechargePolicyTest.kt
```

## 3. Re-apply the edits

Use `01_REMOVED_CODE_INVENTORY.md` as the checklist. In short:

1. `RepositoryModule.kt` - re-add the `RemoteRechargeForwarder` binding.
2. `UssdQueueManager.kt` - re-add the forwarder constructor argument, the
   `NoopRemoteRechargeForwarder`, `tryForward`, the two forwarding branches and the
   `requireOverlay` handling. Or simply `git checkout <good> -- <file>` and re-apply any
   later unrelated changes.
3. `AutoRechargeForegroundService.kt` - re-add the coordinator injection and the 60-second
   poll job.
4. `OnlineAuthRepository.kt` - restore the `RemoteRechargeRequest` model and the six
   request methods (+ JSON mapper).
5. `SettingsDataStore.kt`, `PinPrivacySeams.kt`, `RechargeRequest.kt` - restore
   `preferredRechargeDeviceId` and `requireOverlay`.
6. Account and Transactions UI - restore the preferred-phone chooser, the remote-recharge
   dialog, the "Recharge on another phone" buttons and the `account_recharge_phone_*`
   strings.
7. Tests/fakes - restore the forwarding test and the fake setting.

A shortcut for the edited files, if no unrelated change landed in them since:

```bash
git checkout <good> -- <path>   # then re-apply later commits' changes by hand
```

## 4. Backend

The route (`admin-web/src/app/api/mobile/recharge-requests/route.ts`) and the
`app.recharge_requests` table were **not** removed. If the database migration was never
applied to the target environment, apply `database/migrations/0005_recharge_requests.sql`.

## 5. Before enabling it again

- Decide the product rule: should a phone without an Amtel SIM be able to ask another
  phone to recharge? That is the whole point of the feature.
- Pending `PENDING`/`CLAIMED` rows may exist from old clients. They expire after 10
  minutes from creation (`expires_at`), but a `CLAIMED` row should be reviewed before a
  restored target phone tries to settle it.
- The old `cdar_preferred_recharge_device_id` value may still be stored on phones. A
  restored build would read it again (it was never deleted).
- Re-run: unit tests, `assembleDebug`, and a two-device check with simulated data only.
  Never send a real recharge without explicit approval.
