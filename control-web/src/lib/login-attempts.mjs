import { createHmac } from "node:crypto";

/** Failed sign-ins allowed for one identifier + IP pair inside the window. */
export const LOGIN_ATTEMPT_LIMIT = 8;
export const LOGIN_ATTEMPT_WINDOW_MINUTES = 15;

/** One-way fingerprint so the database never stores usernames, emails or IP addresses. */
export function loginFingerprint(value, secret) {
  if (!secret) throw new Error("AUTH_RATE_LIMIT_SECRET is not configured.");
  return createHmac("sha256", secret).update(String(value ?? "").trim().toLowerCase()).digest("hex");
}

export function loginAttemptKeys(identifier, ip, secret) {
  return {
    identifierKey: loginFingerprint(identifier, secret),
    ipKey: loginFingerprint(ip || "unknown", secret),
  };
}

/**
 * The attempt is inserted before this check, so `recentFailures` includes it.
 * That makes parallel guesses count against each other instead of all passing.
 */
export function loginAttemptBlocked(recentFailures, limit = LOGIN_ATTEMPT_LIMIT) {
  return recentFailures > limit;
}
