import assert from "node:assert/strict";
import test from "node:test";
import {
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
      touchDevice: async () => {},
    });
  }
}

function validated(input) {
  const result = validateSyncRequest(input);
  assert.equal(result.ok, true);
  return result.data;
}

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
  const { updatedAt, ...legacyPayload } = event().payload;
  assert.equal(validateSyncRequest(request(deviceA, [event({ payload: legacyPayload })])).ok, false);
  assert.equal(validateSyncRequest(request(deviceA, [event()])).ok, true);
});

test("rejects upload batches larger than 100 events", () => {
  assert.equal(validateSyncRequest(request(deviceA, Array.from({ length: 101 }, () => event()))).ok, false);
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
  assert.equal(phoneB.cursor, 1);
});
