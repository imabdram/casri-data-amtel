/**
 * Classifies Managed Better Auth responses during sign-in and session lookup.
 *
 * A 403 from Better Auth can mean an invalid origin / CSRF rejection or email verification
 * being required, not a bad password. Treating those (or an upstream 5xx / 429) as wrong
 * credentials misleads the operator and burns the failed-login lockout budget.
 */

const PROVIDER_CONFIGURATION_CODES = new Set([
  "INVALID_ORIGIN",
  "MISSING_OR_NULL_ORIGIN",
  "CROSS_SITE_NAVIGATION_LOGIN_BLOCKED",
  "EMAIL_NOT_VERIFIED",
]);

export function managedAuthErrorCode(body) {
  return typeof body?.code === "string"
    ? body.code
    : typeof body?.error?.code === "string"
      ? body.error.code
      : "";
}

export function managedAuthUnavailable(response, body) {
  const status = Number(response?.status) || 0;
  if (PROVIDER_CONFIGURATION_CODES.has(managedAuthErrorCode(body))) return true;
  return status >= 500 || status === 403 || status === 429;
}
