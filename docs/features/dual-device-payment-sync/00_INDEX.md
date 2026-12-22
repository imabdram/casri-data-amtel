# Dual-device payment event sync — prompt index

Run the numbered prompts in order. `00_AUDIT_AND_CONTRACT.md` is the first implementation prompt; this file is only the index.

1. `00_AUDIT_AND_CONTRACT.md` — inspect the current implementation and approve the contract.
2. `01_PAYMENT_EVENT_MODEL.md` — define the allowlisted domain event.
3. `02_LOCAL_PAYMENT_OUTBOX.md` — persist and queue locally-created events safely.
4. `03_SERVER_EVENT_SYNC.md` — add authenticated server upload/pull support.
5. `04_ANDROID_PULL_APPLY.md` — apply remote events to the Android read model.
6. `05_DEVICE_CAPABILITY_BEHAVIOR.md` — enforce sender/read-only behavior.
7. `06_FAST_REFRESH_AND_PULL.md` — make propagation prompt without unsafe polling.
8. `07_UI_STATUS.md` — expose clear source, status, and capability states.
9. `08_TEST_AND_ROLLOUT.md` — complete synthetic two-device verification and release gates.

The feature must not sync raw SMS, PINs, USSD strings, SIM identifiers, tokens, or credentials. A non-Amtel device may display synchronized status but must never execute remote USSD.

> Note (2026-12-22): phone-to-phone recharge was removed. This folder covers data sync only. See `docs/features/dual-device-recharge/00_INDEX.md` for what was removed and how to restore it.
