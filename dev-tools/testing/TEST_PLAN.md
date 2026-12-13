# Test plan

This plan covers offline unit testing and cautious physical-device verification for **casri data amtel**. Automated tests use simulated SMS and payment data; they never send real USSD recharge commands or perform real-money transactions.

1. Run `dev-tools/scripts/check-environment.ps1` at the start of each session.
2. Run targeted unit tests after a focused change, then `test.ps1 -Unit` before handoff.
3. Connect an approved test phone and run `full-device-check.ps1` before USB tests.
4. Run the relevant cases in `TEST_CASES.md`, recording failures and device details without SMS bodies, PINs, or financial values.
5. Save sanitized Logcat with `logs.ps1`; do not upload it automatically.
