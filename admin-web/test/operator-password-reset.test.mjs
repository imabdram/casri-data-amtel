import assert from "node:assert/strict";
import test from "node:test";
import {
  resetOperatorPassword,
  validateOperatorPasswordReset,
} from "../src/lib/operator-password-reset.mjs";
import { operatorAccessAllowed, operatorAccessFailure } from "../src/lib/operator-access.mjs";

const PASSWORD = "initial-pass-1";
const OPERATOR_ID = "operator-1";
const AUTH_USER_ID = "auth-op-1";

function harness(overrides = {}) {
  const calls = { flags: [], auth: [], revoke: [], logs: [], lookups: [] };
  const deps = {
    sameOrigin: true,
    requireAdmin: async () => ({ id: "admin-1" }),
    operatorId: OPERATOR_ID,
    initialPassword: PASSWORD,
    confirmPassword: PASSWORD,
    findOperator: async (id) => {
      calls.lookups.push(id);
      return { authUserId: AUTH_USER_ID, passwordChangeRequired: false };
    },
    setPasswordChangeRequired: async (id, flag) => {
      calls.flags.push([id, flag]);
    },
    setAuthPassword: async (id, password) => {
      calls.auth.push([id, password]);
      return { ok: true, status: 200 };
    },
    revokeSessions: async (id) => {
      calls.revoke.push(id);
      return { ok: true, status: 200 };
    },
    logger: (message) => calls.logs.push(message),
    ...overrides,
  };
  return { deps, calls };
}

test("rejects unauthenticated callers", async () => {
  const { deps, calls } = harness({ requireAdmin: async () => null });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 401);
  assert.deepEqual(calls.flags, []);
  assert.deepEqual(calls.auth, []);
});

test("rejects cross-origin requests", async () => {
  const { deps, calls } = harness({ sameOrigin: false });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 403);
  assert.deepEqual(calls.auth, []);
});

test("rejects an invalid operator id before lookup", async () => {
  const { deps, calls } = harness({ operatorId: "bad id!" });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 400);
  assert.deepEqual(calls.lookups, []);
});

test("rejects an unknown operator", async () => {
  const { deps } = harness({ findOperator: async () => null });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 404);
});

test("rejects short, long, and mismatched passwords", () => {
  assert.notEqual(validateOperatorPasswordReset({ operatorId: OPERATOR_ID, initialPassword: "short", confirmPassword: "short" }), null);
  assert.notEqual(validateOperatorPasswordReset({ operatorId: OPERATOR_ID, initialPassword: "x".repeat(129), confirmPassword: "x".repeat(129) }), null);
  assert.notEqual(validateOperatorPasswordReset({ operatorId: OPERATOR_ID, initialPassword: PASSWORD, confirmPassword: "different-pass" }), null);
  assert.equal(validateOperatorPasswordReset({ operatorId: OPERATOR_ID, initialPassword: PASSWORD, confirmPassword: PASSWORD }), null);
});

test("successful reset forces a password change and revokes sessions", async () => {
  const { deps, calls } = harness();

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 200);
  assert.deepEqual(calls.flags, [[AUTH_USER_ID, true]]);
  assert.equal(calls.auth.length, 1);
  assert.equal(calls.auth[0][0], AUTH_USER_ID);
  assert.deepEqual(calls.revoke, [AUTH_USER_ID]);
});

test("auth-provider rejection restores the previous flag", async () => {
  const { deps, calls } = harness({
    setAuthPassword: async () => ({ ok: false, status: 401 }),
  });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 502);
  assert.deepEqual(calls.flags, [[AUTH_USER_ID, true], [AUTH_USER_ID, false]]);
  assert.deepEqual(calls.revoke, []);
});

test("auth-provider timeout returns 504 and restores the previous flag", async () => {
  const timeout = Object.assign(new Error("timed out"), { name: "NeonAuthTimeoutError" });
  const { deps, calls } = harness({ setAuthPassword: async () => { throw timeout; } });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 504);
  assert.deepEqual(calls.flags, [[AUTH_USER_ID, true], [AUTH_USER_ID, false]]);
});

test("database flag failure stops before touching the auth provider", async () => {
  const { deps, calls } = harness({
    setPasswordChangeRequired: async () => { throw new Error("db down"); },
  });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 503);
  assert.deepEqual(calls.auth, []);
  assert.deepEqual(calls.revoke, []);
});

test("restore failure after an auth failure is logged and does not crash", async () => {
  let flagCalls = 0;
  const { deps, calls } = harness({
    setAuthPassword: async () => ({ ok: false, status: 500 }),
    setPasswordChangeRequired: async (id, flag) => {
      flagCalls += 1;
      calls.flags.push([id, flag]);
      if (flagCalls > 1) throw new Error("db restore down");
    },
  });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 502);
  assert.ok(calls.logs.some((line) => line.includes("restore failed")));
});

test("session revoke failure still succeeds because the flag blocks APIs", async () => {
  const { deps, calls } = harness({
    revokeSessions: async () => ({ ok: false, status: 500 }),
  });

  const result = await resetOperatorPassword(deps);

  assert.equal(result.status, 200);
  assert.ok(calls.logs.some((line) => line.includes("session revoke")));
});

test("never returns or logs the submitted password", async () => {
  const { deps, calls } = harness();

  const result = await resetOperatorPassword(deps);

  assert.ok(!JSON.stringify(result.body).includes(PASSWORD));
  assert.ok(!calls.logs.join("\n").includes(PASSWORD));
});

test("forced-change flag blocks privileged APIs until the password change succeeds", () => {
  const resetOperator = { passwordChangeRequired: true };

  assert.equal(operatorAccessAllowed(resetOperator), false);
  assert.equal(operatorAccessAllowed(resetOperator, { allowPasswordChange: true }), true);

  const afterChange = { passwordChangeRequired: false };
  assert.equal(operatorAccessAllowed(afterChange), true);
  assert.equal(operatorAccessAllowed(null), false);
});

test("access failures name the reason a phone cannot use its account", () => {
  assert.equal(operatorAccessFailure(null), "account_access_denied");
  assert.equal(operatorAccessFailure({ status: "suspended" }), "account_suspended");
  assert.equal(operatorAccessFailure({ status: "closed" }), "account_inactive");
  assert.equal(
    operatorAccessFailure({ status: "active", passwordChangeRequired: true }),
    "password_change_required",
  );
  assert.equal(
    operatorAccessFailure(
      { status: "active", passwordChangeRequired: true },
      { allowPasswordChange: true },
    ),
    null,
  );
  assert.equal(operatorAccessFailure({ status: "active", passwordChangeRequired: false }), null);
});
