/**
 * Pure validation and limit rules for the authenticated mobile device-management API.
 *
 * The actual two-device cap is also enforced by the `devices_two_active_limit` database
 * trigger, which serializes registration per account. These helpers keep request validation
 * and UI-facing limit state consistent and unit-testable.
 */

export const MAX_ACTIVE_DEVICES = 2;

const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const removalFields = new Set(["currentDeviceId", "deviceId"]);

export function isDeviceId(value) {
  return typeof value === "string" && uuidPattern.test(value);
}

export function validateDeviceRemovalRequest(value) {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return { ok: false, error: "Invalid device removal request." };
  }
  if (Object.keys(value).some((key) => !removalFields.has(key))) {
    return { ok: false, error: "Invalid device removal request." };
  }
  if (!isDeviceId(value.currentDeviceId) || !isDeviceId(value.deviceId)) {
    return { ok: false, error: "Invalid device identifier." };
  }
  if (value.currentDeviceId === value.deviceId) {
    return { ok: false, error: "The phone you are using cannot remove itself." };
  }
  return { ok: true, data: { currentDeviceId: value.currentDeviceId, deviceId: value.deviceId } };
}

export function deviceLimitState(activeDeviceCount) {
  const count = Number.isSafeInteger(activeDeviceCount) && activeDeviceCount > 0 ? activeDeviceCount : 0;
  return {
    count,
    limit: MAX_ACTIVE_DEVICES,
    canRegister: count < MAX_ACTIVE_DEVICES,
    atLimit: count >= MAX_ACTIVE_DEVICES,
  };
}
