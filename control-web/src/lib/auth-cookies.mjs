/**
 * Encoding for the auth cookie bundle the server forwards from Managed Better Auth.
 * The bundle is opaque: these helpers only bound its size and shape before it is
 * parsed or sent back upstream.
 */
export function encodeAuthCookies(cookies) {
  return Buffer.from(JSON.stringify(cookies), "utf8").toString("base64url");
}

export function decodeAuthCookies(encoded) {
  if (!encoded || encoded.length > 6000) return {};
  try {
    const parsed = JSON.parse(Buffer.from(encoded, "base64url").toString("utf8"));
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) return {};
    return Object.fromEntries(
      Object.entries(parsed).filter(
        ([name, value]) =>
          /^[A-Za-z0-9_.\-]+$/.test(name) && typeof value === "string" && value.length < 4096,
      ),
    );
  } catch {
    return {};
  }
}

export function authCookieHeader(cookies) {
  return Object.entries(cookies)
    .map(([name, value]) => `${name}=${value}`)
    .join("; ");
}
