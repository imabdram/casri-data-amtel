export const MAX_SYNC_UPLOAD_EVENTS = 250;
export const MAX_SYNC_RETURN_EVENTS = 500;
/** Defensive bound: real sanitized events are far smaller than this. */
export const MAX_SYNC_EVENT_PAYLOAD_BYTES = 16_384;

const requestFields = new Set(["deviceId", "cursor", "events"]);
const eventFields = new Set([
  "eventId",
  "entityId",
  "entityType",
  "operation",
  "entityVersion",
  "payload",
]);
const customerFields = new Set([
  "name",
  "payingNumber",
  "payingNumber2",
  "rechargeNumber",
  "plan",
  "isEnabled",
  "createdAt",
  "updatedAt",
]);
const sharedEntityTypes = new Set([
  "customer", "transaction", "unknown_payment", "external_recharge", "ignored_number",
  "amtel_sales_event"
]);
const sharedPayloadFields = new Set([
  "schemaVersion", "eventType", "provider", "amount", "status", "plan", "customerRef",
  "providerEventAt", "observedAt", "recordedAt", "senderName", "isDismissed", "rechargeNumber",
  "confirmationRef", "newEvcBalance", "normalizedNumber", "ignoredAt",
  // sanitized fields needed to reconstruct shared read models
  "updatedAt", "timestamp", "uniqueKey", "fingerprint", "customerName", "payingNumber",
  "errorMessage", "amtelConfirmationRef", "sentAt", "deleted", "providerEventTimestamp", "receivedAt",
  // Amtel sale/reversal read model
  "eventRef", "isReversal", "reversedRef"
]);
const plans = new Set(["BULAAL", "BULAAL_LITE", "TANAAD_ZONE_1", "TANAAD_ZONE_2"]);
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export class MobileSyncDeviceError extends Error {
  constructor() {
    super("The registered device is unavailable.");
    this.name = "MobileSyncDeviceError";
  }
}

/** The device row still exists but was removed (revoked). Recovery requires a real sign-in. */
export class MobileSyncDeviceRevokedError extends Error {
  constructor() {
    super("The registered device was removed.");
    this.name = "MobileSyncDeviceRevokedError";
  }
}

function isRecord(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

/** Optional epoch-millis field: absent is fine, otherwise a non-negative safe integer. */
function isOptionalTimestamp(value) {
  return value === undefined || (Number.isSafeInteger(value) && value >= 0);
}

function payloadByteLength(payload) {
  return new TextEncoder().encode(JSON.stringify(payload)).length;
}

function isCustomerPayload(value) {
  if (!isRecord(value) || Object.keys(value).some((key) => !customerFields.has(key))) return false;
  return typeof value.name === "string" && value.name.length > 0 && value.name.length <= 100
    && typeof value.payingNumber === "string" && value.payingNumber.length > 0 && value.payingNumber.length <= 32
    && (value.payingNumber2 === null || value.payingNumber2 === undefined
      || (typeof value.payingNumber2 === "string" && value.payingNumber2.length > 0 && value.payingNumber2.length <= 32))
    && typeof value.rechargeNumber === "string" && value.rechargeNumber.length > 0 && value.rechargeNumber.length <= 32
    && typeof value.plan === "string" && plans.has(value.plan)
    && typeof value.isEnabled === "boolean"
    && Number.isSafeInteger(value.createdAt) && value.createdAt >= 0
    && Number.isSafeInteger(value.updatedAt) && value.updatedAt >= 0;
}

function isSyncEvent(event) {
  if (!isRecord(event) || Object.keys(event).some((key) => !eventFields.has(key))) return false;
  if (event.entityType === "customer") {
    return typeof event.eventId === "string" && uuidPattern.test(event.eventId)
    && typeof event.entityId === "string" && uuidPattern.test(event.entityId)
    && event.entityType === "customer"
    && (event.operation === "upsert" || event.operation === "delete")
    && Number.isSafeInteger(event.entityVersion) && event.entityVersion >= 1
    && (event.operation === "upsert"
      ? isCustomerPayload(event.payload)
      : event.payload === null);
  }
  if (!sharedEntityTypes.has(event.entityType)) return false;
  if (event.operation === "delete") {
    return event.payload === null && (event.entityType === "ignored_number");
  }
  if (event.operation !== "upsert") return false;
  if (typeof event.eventId !== "string" || !uuidPattern.test(event.eventId)
    || typeof event.entityId !== "string" || !uuidPattern.test(event.entityId)
    || !Number.isSafeInteger(event.entityVersion) || event.entityVersion < 1
    || !isRecord(event.payload) || Object.keys(event.payload).some((key) => !sharedPayloadFields.has(key))
    || payloadByteLength(event.payload) > MAX_SYNC_EVENT_PAYLOAD_BYTES) return false;
  const payload = event.payload;
  return payload.schemaVersion === 1
    && typeof payload.eventType === "string" && payload.eventType.length > 0 && payload.eventType.length <= 64
    && (payload.provider === undefined || (typeof payload.provider === "string" && payload.provider.length <= 32))
    && (payload.amount === undefined || (typeof payload.amount === "number" && Number.isFinite(payload.amount) && payload.amount >= 0))
    && (payload.status === undefined || (typeof payload.status === "string" && payload.status.length <= 32))
    && (payload.plan === undefined || plans.has(payload.plan))
    && (payload.customerRef === undefined || payload.customerRef === null || (typeof payload.customerRef === "string" && uuidPattern.test(payload.customerRef)))
    && isOptionalTimestamp(payload.observedAt)
    && isOptionalTimestamp(payload.recordedAt)
    && isOptionalTimestamp(payload.updatedAt)
    && isOptionalTimestamp(payload.timestamp)
    && isOptionalTimestamp(payload.receivedAt)
    && isOptionalTimestamp(payload.ignoredAt)
    && isOptionalTimestamp(payload.sentAt)
    && isOptionalTimestamp(payload.providerEventTimestamp)
    && (payload.eventRef === undefined || typeof payload.eventRef === "string")
    && (payload.isReversal === undefined || typeof payload.isReversal === "boolean")
    && (payload.reversedRef === undefined || typeof payload.reversedRef === "string");
}

export function validateSyncRequest(value) {
  // Request-level problems (shape, device, cursor, batch size) must not be mistaken for a
  // single bad event: Android only quarantines individual events for `invalid_event`.
  if (!isRecord(value) || Object.keys(value).some((key) => !requestFields.has(key))) {
    return { ok: false, code: "invalid_request", error: "Invalid sync request." };
  }
  if (typeof value.deviceId !== "string" || !uuidPattern.test(value.deviceId)
    || !Number.isSafeInteger(value.cursor) || value.cursor < 0
    || !Array.isArray(value.events) || value.events.length > MAX_SYNC_UPLOAD_EVENTS) {
    return { ok: false, code: "invalid_request", error: "Invalid sync request." };
  }
  if (!value.events.every(isSyncEvent)) {
    return { ok: false, code: "invalid_event", error: "The sync batch contains an unsupported or invalid event." };
  }
  return { ok: true, data: value };
}

export async function processCustomerSync(accountId, request, store) {
  return store.transaction(async (tx) => {
    const device = await tx.findActiveDevice(accountId, request.deviceId);
    if (!device) throw new MobileSyncDeviceError();

    for (const event of request.events) {
      await tx.insertEventIfAbsent(accountId, device.id, event);
    }

    const events = await tx.listEventsAfter(accountId, request.cursor, MAX_SYNC_RETURN_EVENTS);
    const cursor = events.length
      ? Math.max(...events.map((event) => Number(event.sequence)))
      : request.cursor;
    await tx.touchDevice(device.id, accountId, cursor);
    return { events, cursor };
  });
}
