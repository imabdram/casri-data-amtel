import assert from "node:assert/strict";
import test from "node:test";
import {
  MAX_ACTIVE_DEVICES,
  deviceLimitState,
  validateDeviceRemovalRequest,
} from "../src/lib/mobile-devices-contract.mjs";

const currentDevice = "a0000000-0000-4000-8000-000000000001";
const otherDevice = "b0000000-0000-4000-8000-000000000002";

test("accepts removal of another device from the current device", () => {
  const result = validateDeviceRemovalRequest({ currentDeviceId: currentDevice, deviceId: otherDevice });
  assert.equal(result.ok, true);
  assert.deepEqual(result.data, { currentDeviceId: currentDevice, deviceId: otherDevice });
});

test("rejects removal of the current device", () => {
  const result = validateDeviceRemovalRequest({ currentDeviceId: currentDevice, deviceId: currentDevice });
  assert.equal(result.ok, false);
  assert.match(result.error, /cannot remove itself/i);
});

test("rejects malformed and unknown fields", () => {
  assert.equal(validateDeviceRemovalRequest(null).ok, false);
  assert.equal(validateDeviceRemovalRequest({ currentDeviceId: "nope", deviceId: otherDevice }).ok, false);
  assert.equal(validateDeviceRemovalRequest({ currentDeviceId: currentDevice }).ok, false);
  assert.equal(
    validateDeviceRemovalRequest({ currentDeviceId: currentDevice, deviceId: otherDevice, accountId: "x" }).ok,
    false
  );
});

test("device limit state never allows more than two active devices", () => {
  assert.equal(MAX_ACTIVE_DEVICES, 2);
  assert.deepEqual(deviceLimitState(0), { count: 0, limit: 2, canRegister: true, atLimit: false });
  assert.deepEqual(deviceLimitState(1), { count: 1, limit: 2, canRegister: true, atLimit: false });
  assert.deepEqual(deviceLimitState(2), { count: 2, limit: 2, canRegister: false, atLimit: true });
  assert.deepEqual(deviceLimitState(5), { count: 5, limit: 2, canRegister: false, atLimit: true });
});
