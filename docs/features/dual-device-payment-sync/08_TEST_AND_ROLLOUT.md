# Prompt 08 — Complete synthetic two-device verification

Read prompts 00–07, `README.md`, `TASKS.md`, build scripts, USB/device scripts, and release guidance.

Create a reproducible, synthetic end-to-end test plan for two enrolled devices on one account:

1. Device A has Amtel capability and receives a simulated payment SMS.
2. Device A parses and records the event, then uploads it.
3. Device B has no Amtel capability, pulls the event, and displays it.
4. Device B cannot invoke USSD or claim that it sent a recharge.
5. Duplicate delivery, offline periods, WorkManager recovery, token expiry, device revocation, account isolation, and first sign-in are verified.

Run targeted tests first, then the required debug/Preview and production-build verification using project scripts. Use simulated data only; never send a real SMS, USSD, recharge, or financial transaction. Record commands, results, timing observations, blockers, and rollback steps in `docs/features/dual-device-payment-sync/ROLLOUT_REPORT.md`. Update `TASKS.md` only with evidence-backed completion; do not mark production-ready when a gate is unresolved.
