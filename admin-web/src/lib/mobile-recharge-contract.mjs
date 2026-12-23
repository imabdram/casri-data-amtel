import { isUuid } from "./uuid.mjs";

const idempotencyPattern = /^[A-Za-z0-9_-]{8,100}$/;

export const rechargeActions = ["claim", "accepted", "rejected", "cancel"];

function hasOnlyKeys(value, allowed) {
  return value !== null && typeof value === "object" && !Array.isArray(value) &&
    Object.keys(value).every((key) => allowed.includes(key));
}

export function validateCreateRequest(body) {
  if (!hasOnlyKeys(body, ["deviceId", "targetDeviceId", "transactionSyncId", "idempotencyKey", "expectedUpdatedAt"])) {
    return { ok: false, error: "Invalid recharge request." };
  }
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const targetDeviceId = typeof body?.targetDeviceId === "string" ? body.targetDeviceId : "";
  const transactionSyncId = typeof body?.transactionSyncId === "string" ? body.transactionSyncId : "";
  const idempotencyKey = typeof body?.idempotencyKey === "string" ? body.idempotencyKey : "";
  const expectedUpdatedAt = typeof body?.expectedUpdatedAt === "number" ? Math.trunc(body.expectedUpdatedAt) : 0;
  if (!isUuid(deviceId) || !isUuid(targetDeviceId) || !isUuid(transactionSyncId)) {
    return { ok: false, error: "Invalid recharge request." };
  }
  if (deviceId === targetDeviceId) return { ok: false, error: "Choose another phone." };
  if (!idempotencyPattern.test(idempotencyKey) || expectedUpdatedAt < 0) {
    return { ok: false, error: "Invalid request key." };
  }
  return {
    ok: true,
    data: { deviceId, targetDeviceId, transactionSyncId, idempotencyKey, expectedUpdatedAt },
  };
}

export function validateListQuery(params) {
  const deviceId = params.get("deviceId") ?? "";
  const requestId = params.get("requestId");
  if (!isUuid(deviceId)) return { ok: false, error: "Invalid device." };
  if (requestId !== null && !isUuid(requestId)) {
    return { ok: false, error: "Invalid recharge request." };
  }
  return { ok: true, data: { deviceId, requestId } };
}

export function validateSettleRequest(body) {
  if (!hasOnlyKeys(body, ["deviceId", "requestId", "action", "message"])) {
    return { ok: false, error: "Invalid recharge request." };
  }
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const requestId = typeof body?.requestId === "string" ? body.requestId : "";
  const action = typeof body?.action === "string" ? body.action : "";
  const message = typeof body?.message === "string" ? body.message.slice(0, 500) : null;
  if (!isUuid(deviceId) || !isUuid(requestId)) {
    return { ok: false, error: "Invalid recharge request." };
  }
  if (!rechargeActions.includes(action)) return { ok: false, error: "Invalid action." };
  return { ok: true, data: { deviceId, requestId, action, message } };
}
