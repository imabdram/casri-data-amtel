/**
 * Shared operator access rule: a forced password change blocks privileged operator APIs.
 * The change-password route is the only caller allowed to pass allowPasswordChange.
 */
export function operatorAccessAllowed(operator, { allowPasswordChange = false } = {}) {
  if (!operator) return false;
  return !operator.passwordChangeRequired || allowPasswordChange;
}
