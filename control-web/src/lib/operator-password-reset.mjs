/**
 * Administrator-assisted operator password reset.
 *
 * The auth provider and the app database cannot share a transaction, so the app-owned
 * `password_change_required` flag is set *before* the provider password changes. That ordering
 * means a partial failure can never leave the new password usable without the forced change:
 * - database flag fails      -> nothing was changed upstream
 * - provider fails / times out -> the previous flag value is restored (best effort)
 * - session revoke fails     -> the forced-change flag still blocks privileged APIs
 */

export const MIN_INITIAL_PASSWORD_LENGTH = 10;
export const MAX_INITIAL_PASSWORD_LENGTH = 128;

const operatorIdPattern = /^[A-Za-z0-9_-]{1,128}$/;

/** Returns a user-facing validation message, or null when the input is valid. */
export function validateOperatorPasswordReset({ operatorId, initialPassword, confirmPassword }) {
  if (typeof operatorId !== "string" || !operatorIdPattern.test(operatorId)) {
    return "Invalid operator.";
  }
  if (
    typeof initialPassword !== "string" ||
    initialPassword.length < MIN_INITIAL_PASSWORD_LENGTH ||
    initialPassword.length > MAX_INITIAL_PASSWORD_LENGTH
  ) {
    return `Enter an initial password between ${MIN_INITIAL_PASSWORD_LENGTH} and ${MAX_INITIAL_PASSWORD_LENGTH} characters.`;
  }
  if (initialPassword !== confirmPassword) {
    return "The initial passwords do not match.";
  }
  return null;
}

function errorName(error) {
  return error && typeof error === "object" && "name" in error
    ? String(error.name)
    : "UnknownError";
}

/**
 * Orchestrates the reset. All effects are injected so the flow can be tested without Neon,
 * Better Auth, or a database. Returns `{ status, body }`; never returns or logs the password.
 */
export async function resetOperatorPassword({
  sameOrigin,
  requireAdmin,
  operatorId,
  initialPassword,
  confirmPassword,
  findOperator,
  setPasswordChangeRequired,
  setAuthPassword,
  revokeSessions,
  logger,
}) {
  const log = typeof logger === "function" ? logger : () => {};
  if (!sameOrigin) return { status: 403, body: { error: "Request rejected." } };

  const admin = await requireAdmin();
  if (!admin) return { status: 401, body: { error: "Unauthorized." } };

  const validationError = validateOperatorPasswordReset({
    operatorId,
    initialPassword,
    confirmPassword,
  });
  if (validationError) return { status: 400, body: { error: validationError } };

  let operator;
  try {
    operator = await findOperator(operatorId);
  } catch (error) {
    log(`operator lookup failed: ${errorName(error)}`);
    return { status: 503, body: { error: "Password reset is temporarily unavailable. Try again." } };
  }
  if (!operator?.authUserId) return { status: 404, body: { error: "Operator not found." } };

  const previousFlag = operator.passwordChangeRequired === true;
  try {
    await setPasswordChangeRequired(operator.authUserId, true);
  } catch (error) {
    log(`password-change flag update failed: ${errorName(error)}`);
    return {
      status: 503,
      body: { error: "The operator could not be prepared for a password reset. Try again." },
    };
  }

  const restoreFlag = async () => {
    try {
      await setPasswordChangeRequired(operator.authUserId, previousFlag);
    } catch (error) {
      log(`password-change flag restore failed: ${errorName(error)}`);
    }
  };

  let authResult;
  try {
    authResult = await setAuthPassword(operator.authUserId, initialPassword);
  } catch (error) {
    await restoreFlag();
    if (errorName(error) === "NeonAuthTimeoutError") {
      log("managed-auth password reset timed out");
      return {
        status: 504,
        body: { error: "The managed authentication service did not respond in time. The operator may be asked to change their password at next sign-in." },
      };
    }
    log(`managed-auth password reset failed: ${errorName(error)}`);
    return {
      status: 502,
      body: { error: "The managed authentication service rejected the password reset. Try again or check the managed-auth configuration." },
    };
  }
  if (!authResult?.ok) {
    await restoreFlag();
    log(`managed-auth set-user-password rejected request with status ${Number(authResult?.status) || 0}`);
    return {
      status: 502,
      body: { error: "The managed authentication service rejected the password reset. Try again or check the managed-auth configuration." },
    };
  }

  // Best effort: the forced-change flag already blocks privileged APIs even if this fails.
  try {
    const revoked = await revokeSessions(operator.authUserId);
    if (!revoked?.ok) {
      log(`managed-auth session revoke rejected with status ${Number(revoked?.status) || 0}`);
    }
  } catch (error) {
    log(`managed-auth session revoke failed: ${errorName(error)}`);
  }

  return {
    status: 200,
    body: {
      ok: true,
      message: "Initial password reset. The operator must choose a new password at next sign-in.",
    },
  };
}
