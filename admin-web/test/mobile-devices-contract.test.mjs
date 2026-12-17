import assert from "node:assert/strict";
import test from "node:test";
import { validateDeviceRemovalRequest } from "../src/lib/mobile-devices-contract.mjs";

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

test("device removal validation remains available for any number of devices", () => {
  assert.equal(validateDeviceRemovalRequest({ currentDeviceId: currentDevice, deviceId: otherDevice }).ok, true);
});
