# Prompt 05 — Enforce device capability behavior

Read prompts 00–04 and inspect `OnlineAuthRepository`, device registration flags, `AndroidAutomationReadiness`, `UssdQueueManager`, settings values, and recharge UI/actions.

Define and implement the capability rules: a device with a valid Amtel sending SIM may perform local USSD under existing safety gates; a device without that capability may read synchronized payment status but must not send or queue a recharge. Capability must be derived from current local setup and server registration, not from a user-editable “ready” label. (The remote-recharge claim path this prompt also covered was removed on 2026-12-22; see `docs/features/dual-device-recharge/00_INDEX.md`.)

Keep customer sync and read access available on a non-Amtel device. Make blocked actions explain the reason and provide setup guidance without exposing secrets. Add tests for both capabilities, SIM changes, revoked devices, offline state, and attempts to trigger USSD from a remote event. Do not implement remote USSD execution.
