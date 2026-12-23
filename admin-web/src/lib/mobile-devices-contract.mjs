import { isUuid } from "./uuid.mjs";

const removalFields = new Set(["currentDeviceId", "deviceId"]);

export function isDeviceId(value) {
  return isUuid(value);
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
