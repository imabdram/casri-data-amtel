import { managedAuthErrorCode } from "./managed-auth-failures.mjs";

const DUPLICATE_CODES = new Set([
  "USER_ALREADY_EXISTS",
  "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL",
]);

/**
 * Managed Better Auth reports an existing email from `admin/create-user` as
 * 400 USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL (some deployments use 409/422).
 * Match the reason, not just the status, so unrelated validation errors are not
 * mislabelled as "username or email already in use".
 */
export function managedAuthCreateDuplicate(response, body) {
  const status = Number(response?.status) || 0;
  if (status === 409) return true;
  if (status < 400 || status >= 500) return false;
  if (DUPLICATE_CODES.has(managedAuthErrorCode(body))) return true;
  const message = [
    typeof body?.message === "string" ? body.message : "",
    typeof body?.error?.message === "string" ? body.error.message : "",
  ].join(" ").toLowerCase();
  return message.includes("already exists") || message.includes("already in use");
}
