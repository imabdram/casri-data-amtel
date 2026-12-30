import assert from "node:assert/strict";
import test from "node:test";
import { managedAuthErrorCode, managedAuthUnavailable } from "../src/lib/managed-auth-failures.mjs";

test("invalid credentials are reported as bad credentials", () => {
  assert.equal(managedAuthUnavailable({ status: 401 }, { code: "INVALID_EMAIL_OR_PASSWORD" }), false);
  assert.equal(managedAuthUnavailable({ status: 400 }, { code: "INVALID_EMAIL" }), false);
  assert.equal(managedAuthUnavailable({ status: 422 }, {}), false);
  assert.equal(managedAuthUnavailable({ status: 200 }, null), false);
});

test("provider configuration and outages are not reported as bad credentials", () => {
  assert.equal(managedAuthUnavailable({ status: 403 }, { code: "INVALID_ORIGIN" }), true);
  assert.equal(managedAuthUnavailable({ status: 403 }, { error: { code: "EMAIL_NOT_VERIFIED" } }), true);
  assert.equal(managedAuthUnavailable({ status: 403 }, {}), true);
  assert.equal(managedAuthUnavailable({ status: 503 }, {}), true);
  assert.equal(managedAuthUnavailable({ status: 429 }, {}), true);
  assert.equal(managedAuthErrorCode({ error: { code: "INVALID_ORIGIN" } }), "INVALID_ORIGIN");
});
