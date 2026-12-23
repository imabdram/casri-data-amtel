import assert from "node:assert/strict";
import test from "node:test";
import { authCookieHeader, decodeAuthCookies, encodeAuthCookies } from "../src/lib/auth-cookies.mjs";
import {
  LOGIN_ATTEMPT_LIMIT,
  loginAttemptBlocked,
  loginAttemptKeys,
  loginFingerprint,
} from "../src/lib/login-attempts.mjs";
import { isSameOrigin } from "../src/lib/request-guards.mjs";
import { isUuid } from "../src/lib/uuid.mjs";

test("uuid helper accepts real ids and rejects lookalikes", () => {
  assert.equal(isUuid("a0000000-0000-4000-8000-000000000001"), true);
  assert.equal(isUuid("------------------------------------"), false);
  assert.equal(isUuid("not-a-uuid"), false);
  assert.equal(isUuid(null), false);
});

test("cookie bundle round-trips and drops unsafe entries", () => {
  const encoded = encodeAuthCookies({
    session: "abc",
    "bad name": "x",
    tooLong: "y".repeat(4096),
  });
  const decoded = decodeAuthCookies(encoded);

  assert.deepEqual(decoded, { session: "abc" });
  assert.equal(authCookieHeader(decoded), "session=abc");
});

test("cookie bundle rejects junk and oversized input", () => {
  assert.deepEqual(decodeAuthCookies(undefined), {});
  assert.deepEqual(decodeAuthCookies("not json"), {});
  assert.deepEqual(decodeAuthCookies(encodeAuthCookies([1, 2])), {});
  assert.deepEqual(decodeAuthCookies("a".repeat(6001)), {});
});

test("fingerprints are stable, case-insensitive and bound to the secret", () => {
  assert.equal(
    loginFingerprint("User@Example.com", "secret"),
    loginFingerprint("  user@example.com ", "secret"),
  );
  assert.notEqual(loginFingerprint("user", "one"), loginFingerprint("user", "two"));
  assert.throws(() => loginFingerprint("user", undefined));
});

test("attempt keys pair the identifier with the ip", () => {
  const first = loginAttemptKeys("user", "1.2.3.4", "secret");
  const second = loginAttemptKeys("user", "1.2.3.5", "secret");

  assert.equal(first.identifierKey, second.identifierKey);
  assert.notEqual(first.ipKey, second.ipKey);
});

test("the reserved attempt counts against the limit", () => {
  assert.equal(loginAttemptBlocked(LOGIN_ATTEMPT_LIMIT), false);
  assert.equal(loginAttemptBlocked(LOGIN_ATTEMPT_LIMIT + 1), true);
});

test("same-origin guard rejects another origin but allows non-browser clients", () => {
  assert.equal(isSameOrigin(undefined, "https://admin.example"), true);
  assert.equal(isSameOrigin("https://admin.example", "https://admin.example"), true);
  assert.equal(isSameOrigin("https://evil.example", "https://admin.example"), false);
});
