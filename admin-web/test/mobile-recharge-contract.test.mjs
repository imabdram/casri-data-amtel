import assert from "node:assert/strict";
import test from "node:test";
import {
  validateCreateRequest,
  validateListQuery,
  validateSettleRequest,
} from "../src/lib/mobile-recharge-contract.mjs";

const sourceDevice = "a0000000-0000-4000-8000-000000000001";
const targetDevice = "b0000000-0000-4000-8000-000000000002";
const requestId = "c0000000-0000-4000-8000-000000000003";
const transactionSyncId = "d0000000-0000-4000-8000-000000000004";

function createBody(overrides = {}) {
  return {
    deviceId: sourceDevice,
    targetDeviceId: targetDevice,
    transactionSyncId,
    idempotencyKey: "request-key-0001",
    expectedUpdatedAt: 1730000000000,
    ...overrides,
  };
}

test("accepts a well-formed create request", () => {
  const result = validateCreateRequest(createBody());
  assert.equal(result.ok, true);
  assert.deepEqual(result.data, createBody());
});

test("rejects a request that targets this phone", () => {
  const result = validateCreateRequest(createBody({ targetDeviceId: sourceDevice }));
  assert.equal(result.ok, false);
  assert.match(result.error, /another phone/i);
});

test("rejects malformed ids, keys and versions", () => {
  assert.equal(validateCreateRequest(null).ok, false);
  assert.equal(validateCreateRequest(createBody({ deviceId: "nope" })).ok, false);
  assert.equal(validateCreateRequest(createBody({ transactionSyncId: "nope" })).ok, false);
  assert.equal(validateCreateRequest(createBody({ idempotencyKey: "short" })).ok, false);
  assert.equal(validateCreateRequest(createBody({ expectedUpdatedAt: -1 })).ok, false);
});

test("rejects unknown fields such as accountId", () => {
  assert.equal(validateCreateRequest(createBody({ accountId: sourceDevice })).ok, false);
});

test("list query accepts a device and an optional request id", () => {
  const params = new URLSearchParams({ deviceId: targetDevice, requestId });
  assert.deepEqual(validateListQuery(params), {
    ok: true,
    data: { deviceId: targetDevice, requestId },
  });
  const withoutRequest = validateListQuery(new URLSearchParams({ deviceId: targetDevice }));
  assert.equal(withoutRequest.ok, true);
  assert.equal(withoutRequest.data.requestId, null);
});

test("list query rejects malformed values", () => {
  assert.equal(validateListQuery(new URLSearchParams()).ok, false);
  assert.equal(validateListQuery(new URLSearchParams({ deviceId: "x" })).ok, false);
  assert.equal(validateListQuery(new URLSearchParams({ deviceId: targetDevice, requestId: "x" })).ok, false);
});

test("settle request accepts the four allowed actions", () => {
  for (const action of ["claim", "accepted", "rejected", "cancel"]) {
    const result = validateSettleRequest({ deviceId: targetDevice, requestId, action });
    assert.equal(result.ok, true, action);
  }
});

test("settle request truncates messages and rejects bad input", () => {
  const long = "x".repeat(600);
  const result = validateSettleRequest({ deviceId: targetDevice, requestId, action: "rejected", message: long });
  assert.equal(result.ok, true);
  assert.equal(result.data.message.length, 500);

  assert.equal(validateSettleRequest({ deviceId: targetDevice, requestId, action: "send" }).ok, false);
  assert.equal(validateSettleRequest({ deviceId: "x", requestId, action: "claim" }).ok, false);
  assert.equal(validateSettleRequest({ deviceId: targetDevice, requestId, action: "claim", extra: true }).ok, false);
});
