/**
 * Shared operator access rule: a forced password change blocks privileged operator APIs.
 * The change-password route is the only caller allowed to pass allowPasswordChange.
 */
export function operatorAccessAllowed(operator, { allowPasswordChange = false } = {}) {
  if (!operator) return false;
  return !operator.passwordChangeRequired || allowPasswordChange;
}

/**
 * Maps an operator row to the reason a mobile client cannot use it, or null when allowed.
 * Kept pure so the status rules can be tested without a database.
 */
export function operatorAccessFailure(operator, { allowPasswordChange = false } = {}) {
  if (!operator) return "account_access_denied";
  if (operator.status === "suspended") return "account_suspended";
  if (operator.status !== "active" && operator.status !== "invited") return "account_inactive";
  if (!operatorAccessAllowed(operator, { allowPasswordChange })) return "password_change_required";
  return null;
}
