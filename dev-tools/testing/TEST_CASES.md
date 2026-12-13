# Test cases

| ID | Area | Expected result |
| --- | --- | --- |
| ENV-01 | Environment | Java, SDK, ADB, wrapper, and Git are detected. |
| BUILD-01 | Debug build | `assembleDebug` succeeds and APK is present. |
| UNIT-01 | Parsers | Simulated SAHAL, MYCASH, EVC, and Amtel 913 samples parse correctly. |
| SMS-01 | SMS flow | A simulated supported SMS creates the expected transaction without exposing its content in logs. |
| USSD-01 | SIM selection | Test USSD flow uses the selected SIM and no real recharge command is sent. |
| DB-01 | Persistence | Data survives restart and migration tests pass. |
| BG-01 | Background | App restart and phone reboot preserve expected service behavior. |
| DEVICE-01 | Installation | `adb install -r` updates the app without uninstalling or clearing data. |
| DEVICE-02 | Permissions | Required permissions are reviewed and granted manually where appropriate. |
| E2E-01 | Release readiness | Complete the full offline/device flow with simulated data and record known failures. |
