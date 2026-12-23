/**
 * CSRF guard for cookie-authenticated routes. Browsers send Origin on cross-site
 * POSTs; a missing Origin is allowed for non-browser clients (the mobile app).
 */
export function isSameOrigin(origin, requestOrigin) {
  return !origin || origin === requestOrigin;
}
