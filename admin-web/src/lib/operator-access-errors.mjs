/**
 * Shared HTTP response for `resolveOperatorAccess` failures across mobile endpoints,
 * so an outage or forced password change is never flattened into "wrong credentials".
 */
export const operatorAccessErrors = {
  authentication_required: { status: 401, error: "Your sign-in expired. Sign in again." },
  auth_unavailable: { status: 503, error: "Sign-in is temporarily unavailable. Try again." },
  account_access_denied: { status: 403, error: "This account is not available for this operator." },
  account_suspended: { status: 403, error: "This account is suspended. Contact an administrator." },
  account_inactive: { status: 403, error: "This account is not active yet." },
  password_change_required: { status: 403, error: "Change your password before continuing." },
};

export function operatorAccessFailureResponse(reason, headers = {}) {
  const failure = operatorAccessErrors[reason] ?? operatorAccessErrors.authentication_required;
  return { status: failure.status, body: { code: reason, error: failure.error }, headers };
}
