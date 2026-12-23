import assert from "node:assert/strict";
import test from "node:test";
import { randomUUID } from "node:crypto";
import {
  MAX_SYNC_EVENT_PAYLOAD_BYTES,
  MAX_SYNC_RETURN_EVENTS,
  MAX_SYNC_UPLOAD_EVENTS,
  MobileSyncDeviceError,
  processCustomerSync,
  validateSyncRequest,
} from "../src/lib/mobile-sync-contract.mjs";

const accountA = "account-a";
const accountB = "account-b";
const deviceA = "a0000000-0000-4000-8000-000000000001";
const deviceB = "b0000000-0000-4000-8000-000000000002";
const eventId = "c0000000-0000-4000-8000-000000000003";
const entityId = "d0000000-0000-4000-8000-000000000004";

function event(overrides = {}) {
  return {
    eventId,
    entityId,
    entityType: "customer",
    operation: "upsert",
    entityVersion: 1,
    payload: {
      name: "Synthetic Customer",
      payingNumber: "252710000001",
      payingNumber2: null,
      rechargeNumber: "252710000002",
      plan: "BULAAL",
      isEnabled: true,
      createdAt: 1_700_000_000_000,
      updatedAt: 1_700_000_000_000,
    },
    ...overrides,
  };
}

function request(deviceId, events = [], cursor = 0) {
  return { deviceId, events, cursor };
}

class MemorySyncStore {
  devices = new Map();
  events = [];
  nextSequence = 1;

  async transaction(work) {
    return work({
      findActiveDevice: async (accountId, id) =>
        this.devices.get(id)?.accountId === accountId && !this.devices.get(id)?.revokedAt ? { id } : null,
      insertEventIfAbsent: async (accountId, deviceId, incoming) => {
        if (this.events.some((saved) => saved.accountId === accountId && saved.eventId === incoming.eventId)) return;
        this.events.push({
          ...incoming,
          accountId,
          deviceId,
          sequence: this.nextSequence++,
        });
      },
      listEventsAfter: async (accountId, cursor, limit) =>
        this.events.filter((saved) => saved.accountId === accountId && saved.sequence > cursor).slice(0, limit),
      touchDevice: async () => {},    });
  }
}

function validated(input) {
  const result = validateSyncRequest(input);
  assert.equal(result.ok, true);
  return result.data;
}

test("distinguishes request-level from event-level validation failures", () => {
  const badDevice = validateSyncRequest({ deviceId: "not-a-uuid", cursor: 0, events: [] });
  const badCursor = validateSyncRequest({ deviceId: deviceA, cursor: -1, events: [] });
  const unknownField = validateSyncRequest({ ...request(deviceA), pin: "1234" });
  const badEvent = validateSyncRequest(request(deviceA, [event({ entityType: "not_real" })]));

  for (const result of [badDevice, badCursor, unknownField]) {
    assert.equal(result.ok, false);
    assert.equal(result.code, "invalid_request");
  }
  assert.equal(badEvent.ok, false);
  assert.equal(badEvent.code, "invalid_event");
});

test("rejects secrets and unknown fields in event and customer payloads", () => {
  const topLevelSecret = validateSyncRequest({ ...request(deviceA), pin: "1234" });
  const eventSecret = validateSyncRequest(request(deviceA, [event({ rawSms: "private" })]));
  const payloadSecret = validateSyncRequest(request(deviceA, [event({
    payload: { ...event().payload, pin: "1234" },
  })]));

  assert.equal(topLevelSecret.ok, false);
  assert.equal(eventSecret.ok, false);
  assert.equal(payloadSecret.ok, false);
});

test("requires updatedAt in customer sync payloads", () => {
  const legacyPayload = { ...event().payload };
  delete legacyPayload.updatedAt;
  assert.equal(validateSyncRequest(request(deviceA, [event({ payload: legacyPayload })])).ok, false);
  assert.equal(validateSyncRequest(request(deviceA, [event()])).ok, true);
});

test("rejects upload batches larger than the contract limit", () => {
  assert.equal(
    validateSyncRequest(request(deviceA, Array.from({ length: MAX_SYNC_UPLOAD_EVENTS + 1 }, () => event()))).ok,
    false
  );
  assert.equal(
    validateSyncRequest(request(deviceA, Array.from({ length: MAX_SYNC_UPLOAD_EVENTS }, () => event()))).ok,
    true
  );
});

test("accepts Amtel sale and reversal read-model events", () => {
  const sale = event({
    entityType: "amtel_sales_event",
    payload: {
      schemaVersion: 1,
      eventType: "amtel_sale_upsert",
      eventRef: "SALE-1",
      amount: 2,
      isReversal: false,
      timestamp: 1_700_000_000_000,
      receivedAt: 1_700_000_000_100,
      updatedAt: 1_700_000_000_100,
    },
  });
  const reversal = event({
    entityType: "amtel_sales_event",
    payload: {
      schemaVersion: 1,
      eventType: "amtel_sale_upsert",
      eventRef: "REV-1",
      reversedRef: "SALE-1",
      amount: 2,
      isReversal: true,
      timestamp: 1_700_000_001_000,
      receivedAt: 1_700_000_001_100,
      updatedAt: 1_700_000_001_100,
    },
  });

  assert.equal(validateSyncRequest(request(deviceA, [sale, reversal])).ok, true);
  assert.equal(validateSyncRequest(request(deviceA, [event({
    entityType: "amtel_sales_event",
    payload: { ...sale.payload, isReversal: "yes" },
  })])).ok, false);
});

test("rejects oversized shared payloads, invalid timestamps, and unknown plans", () => {
  const base = { schemaVersion: 1, eventType: "transaction_upsert", updatedAt: 1 };
  const valid = event({ entityType: "transaction", payload: base });
  const oversized = event({
    entityType: "transaction",
    payload: { ...base, errorMessage: "x".repeat(MAX_SYNC_EVENT_PAYLOAD_BYTES) },
  });
  const negativeTimestamp = event({
    entityType: "transaction",
    payload: { ...base, updatedAt: -1 },
  });
  const fractionalTimestamp = event({
    entityType: "transaction",
    payload: { ...base, receivedAt: 1.5 },
  });
  const unknownPlan = event({
    entityType: "transaction",
    payload: { ...base, plan: "NOT_A_PLAN" },
  });

  assert.equal(validateSyncRequest(request(deviceA, [valid])).ok, true);
  for (const rejected of [oversized, negativeTimestamp, fractionalTimestamp, unknownPlan]) {
    assert.equal(validateSyncRequest(request(deviceA, [rejected])).ok, false);
  }
});

test("accepts transaction status updates and unknown-payment tombstones", () => {
  const transaction = event({
    entityType: "transaction",
    payload: {
      schemaVersion: 1,
      eventType: "transaction_upsert",
      uniqueKey: "SAHAL-1",
      provider: "SAHAL",
      customerName: "Synthetic Customer",
      payingNumber: "252710000001",
      rechargeNumber: "252710000002",
      amount: 2.5,
      plan: "BULAAL",
      status: "CONFIRMED",
      timestamp: 1_700_000_000_000,
      receivedAt: 1_700_000_000_100,
      fingerprint: "fp-1",
      updatedAt: 1_700_000_000_200,
      amtelConfirmationRef: "REF-1",
    },
  });
  const tombstone = event({
    entityType: "unknown_payment",
    payload: {
      schemaVersion: 1,
      eventType: "unknown_payment_upsert",
      uniqueKey: "MYCASH-1",
      provider: "MYCASH",
      senderName: "Sender",
      payingNumber: "252710000003",
      amount: 1,
      isDismissed: true,
      timestamp: 1_700_000_000_000,
      receivedAt: 1_700_000_000_100,
      fingerprint: "fp-2",
      updatedAt: 1_700_000_000_200,
      deleted: true,
    },
  });

  assert.equal(validateSyncRequest(request(deviceA, [transaction, tombstone])).ok, true);
});

test("only ignored numbers may be deleted", () => {
  const deleted = (entityType) => event({ entityType, operation: "delete", payload: null });

  assert.equal(validateSyncRequest(request(deviceA, [deleted("ignored_number")])).ok, true);
  for (const entityType of ["transaction", "unknown_payment", "external_recharge", "amtel_sales_event"]) {
    assert.equal(validateSyncRequest(request(deviceA, [deleted(entityType)])).ok, false, entityType);
  }
});

test("only returns events belonging to the authenticated account", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA });
  store.devices.set(deviceB, { accountId: accountB });

  await processCustomerSync(accountA, validated(request(deviceA, [event()])), store);
  const accountBResult = await processCustomerSync(accountB, validated(request(deviceB)), store);

  assert.equal(accountBResult.events.length, 0);
  assert.equal(store.events[0].accountId, accountA);
});

test("rejects a device registered to another account", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA });

  await assert.rejects(
    processCustomerSync(accountB, validated(request(deviceA)), store),
    MobileSyncDeviceError
  );
});

test("revoked devices cannot sync", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA, revokedAt: "2026-12-15T00:00:00.000Z" });

  await assert.rejects(
    processCustomerSync(accountA, validated(request(deviceA)), store),
    MobileSyncDeviceError
  );
});

test("duplicate upload retries are idempotent within an account", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA });
  const retry = validated(request(deviceA, [event()]));

  await processCustomerSync(accountA, retry, store);
  await processCustomerSync(accountA, retry, store);

  assert.equal(store.events.length, 1);
});

test("two registered devices converge by pulling the same customer event", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA });
  store.devices.set(deviceB, { accountId: accountA });

  await processCustomerSync(accountA, validated(request(deviceA, [event()])), store);
  const phoneB = await processCustomerSync(accountA, validated(request(deviceB)), store);

  assert.equal(phoneB.events.length, 1);
  assert.equal(phoneB.events[0].entityId, entityId);
  assert.equal(phoneB.events[0].payload.name, "Synthetic Customer");
  // Origin is returned so a phone can skip echoes of its own uploads.
  assert.equal(phoneB.events[0].deviceId, deviceA);
  assert.equal(phoneB.cursor, 1);
});

test("a fresh device restores a multi-page history without skipping events", async () => {
  const store = new MemorySyncStore();
  store.devices.set(deviceA, { accountId: accountA });
  store.devices.set(deviceB, { accountId: accountA });

  const total = MAX_SYNC_RETURN_EVENTS + 25;
  const entityIds = [];
  for (let start = 0; start < total; start += MAX_SYNC_UPLOAD_EVENTS) {
    const batch = Array.from(
      { length: Math.min(MAX_SYNC_UPLOAD_EVENTS, total - start) },
      (_, index) => {
        const entityId = randomUUID();
        entityIds.push(entityId);
        return event({
          eventId: randomUUID(),
          entityId,
          payload: { ...event().payload, name: `Synthetic Customer ${start + index}` },
        });
      },
    );
    await processCustomerSync(accountA, validated(request(deviceA, batch)), store);
  }

  // A brand-new installation starts at cursor 0 and pulls page by page.
  let cursor = 0;
  const pulled = [];
  for (let pages = 0; pages < 20; pages++) {
    const page = await processCustomerSync(accountA, validated(request(deviceB, [], cursor)), store);
    pulled.push(...page.events.map((saved) => saved.entityId));
    cursor = page.cursor;
    if (page.events.length < MAX_SYNC_RETURN_EVENTS) break;
  }

  assert.equal(pulled.length, total);
  assert.equal(new Set(pulled).size, total);
  assert.deepEqual(new Set(pulled), new Set(entityIds));
});
