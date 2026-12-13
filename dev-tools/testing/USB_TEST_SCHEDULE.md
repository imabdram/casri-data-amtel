# USB physical-device testing schedule

- Every development session: check USB connection and ADB authorization.
- After SMS parser changes: test all applicable simulated SMS formats on the device.
- After USSD changes: test SIM selection and USSD behavior with safe/simulated flows only.
- After database changes: test persistence and migrations.
- After background changes: test app restart and phone reboot.
- Before release: complete full end-to-end testing.

Never automatically send real USSD recharge commands or perform real-money transactions. Use simulated test data and obtain explicit approval before any real transaction.
