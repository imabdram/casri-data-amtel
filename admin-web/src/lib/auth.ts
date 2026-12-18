import { NextRequest, NextResponse } from "next/server";
import { requireDatabase } from "@/lib/database";
import { operatorAccessAllowed } from "@/lib/operator-access.mjs";

export type AuthCookieMap = Record<string, string>;
export type AuthUser = { id: string; email: string; name?: string; emailVerified: boolean };
export type AdminPrincipal = { id: string; email: string; username: string; passwordChangeRequired: boolean };
export type OperatorPrincipal = { id: string; email: string; username: string; accountId: string; status: string; passwordChangeRequired: boolean };

const cookieName = process.env.ADMIN_SESSION_COOKIE || "casri_admin_session";

export const NEON_AUTH_REQUEST_TIMEOUT_MS = 15_000;

export class NeonAuthTimeoutError extends Error {
  constructor(path: string) {
    super(`Managed auth request timed out: ${path}`);
    this.name = "NeonAuthTimeoutError";
  }
}

export function authBaseUrl() {
  const value = process.env.NEON_AUTH_BASE_URL?.trim();
  if (!value) throw new Error("Neon Managed Better Auth is not configured.");
  const url = new URL(value);
  if (url.protocol !== "https:" && process.env.NODE_ENV === "production") {
    throw new Error("NEON_AUTH_BASE_URL must use HTTPS in production.");
  }
  return value.replace(/\/$/, "");
}

export function getCookieName() {
  return cookieName;
}

export function cookieMapFromAuthResponse(response: Response): AuthCookieMap {
  const lines = response.headers.getSetCookie?.() ?? [];
  const cookies: AuthCookieMap = {};
  for (const line of lines) {
    const pair = line.split(";", 1)[0];
    const separator = pair.indexOf("=");
    if (separator > 0) cookies[pair.slice(0, separator)] = pair.slice(separator + 1);
  }
  return cookies;
}

export function encodeAuthCookies(cookies: AuthCookieMap) {
  return Buffer.from(JSON.stringify(cookies), "utf8").toString("base64url");
}

export function decodeAuthCookies(encoded?: string | null): AuthCookieMap {
  if (!encoded || encoded.length > 6000) return {};
  try {
    const parsed: unknown = JSON.parse(Buffer.from(encoded, "base64url").toString("utf8"));
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) return {};
    return Object.fromEntries(
      Object.entries(parsed).filter(([name, value]) =>
        /^[A-Za-z0-9_.\-]+$/.test(name) && typeof value === "string" && value.length < 4096,
      ),
    ) as AuthCookieMap;
  } catch {
    return {};
  }
}

export function authCookieHeader(cookies: AuthCookieMap) {
  return Object.entries(cookies).map(([name, value]) => `${name}=${value}`).join("; ");
}

export function attachAuthCookies(response: NextResponse, cookies: AuthCookieMap) {
  if (Object.keys(cookies).length === 0) return response;
  response.cookies.set(cookieName, encodeAuthCookies(cookies), {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax",
    path: "/",
    maxAge: 60 * 60 * 24 * 30,
  });
  return response;
}

export function setMobileCookies(response: NextResponse, cookies: AuthCookieMap) {
  response.headers.set("Cache-Control", "no-store");
  response.headers.set("X-Casri-Session-Cookies", encodeAuthCookies(cookies));
  return response;
}

function requestCookies(request: NextRequest): AuthCookieMap {
  return decodeAuthCookies(request.cookies.get(cookieName)?.value);
}

export async function neonAuthRequest(
  path: string,
  options: {
    cookies?: AuthCookieMap;
    method?: string;
    body?: unknown;
    headers?: HeadersInit;
    timeoutMs?: number;
  } = {},
) {
  const headers = new Headers({ accept: "application/json" });
  new Headers(options.headers).forEach((value, key) => headers.set(key, value));
  if (options.cookies && Object.keys(options.cookies).length) {
    headers.set("cookie", authCookieHeader(options.cookies));
  }
  if (options.body !== undefined) headers.set("content-type", "application/json");

  const timeoutMs = options.timeoutMs ?? NEON_AUTH_REQUEST_TIMEOUT_MS;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(`${authBaseUrl()}/${path.replace(/^\//, "")}`, {
      method: options.method ?? "GET",
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      cache: "no-store",
      redirect: "manual",
      signal: controller.signal,
    });
  } catch (error) {
    if (controller.signal.aborted) throw new NeonAuthTimeoutError(path);
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

export async function getAuthUserFromCookies(cookies: AuthCookieMap, origin?: string): Promise<AuthUser | null> {
  if (!Object.keys(cookies).length) return null;
  try {
    const response = await neonAuthRequest("get-session", { cookies, headers: origin ? { Origin: origin } : undefined });
    if (!response.ok) return null;
    const json = await response.json();
    const user = json?.user;
    if (typeof user?.id !== "string" || typeof user?.email !== "string") return null;
    return {
      id: user.id,
      email: user.email,
      name: typeof user.name === "string" ? user.name : undefined,
      emailVerified: user.emailVerified === true,
    };
  } catch {
    return null;
  }
}

export async function getAuthUser(request: NextRequest): Promise<AuthUser | null> {
  return getAuthUserFromCookies(requestCookies(request), request.nextUrl.origin);
}

export async function requireAdmin(request: NextRequest, allowPasswordChange = false): Promise<AdminPrincipal | null> {
  const user = await getAuthUser(request);
  if (!user) return null;
  const sql = requireDatabase();
  const [admin] = await sql<AdminPrincipal[]>`
    select auth_user_id as id, email::text, username::text,
      password_change_required as "passwordChangeRequired"
    from app.admin_users
    where auth_user_id = ${user.id} and is_active = true
    limit 1
  `;
  return admin && (!admin.passwordChangeRequired || allowPasswordChange) ? admin : null;
}

export type OperatorAccessFailure =
  | "authentication_required"
  | "account_access_denied"
  | "account_suspended"
  | "account_inactive"
  | "password_change_required";

export type OperatorAccess =
  | { ok: true; operator: OperatorPrincipal }
  | { ok: false; reason: OperatorAccessFailure };

/**
 * Distinguishes an expired/missing session from a suspended account, an account the
 * operator no longer belongs to, and a forced password change. Mobile clients use the
 * reason to decide whether re-signing in can actually recover sync.
 */
export async function resolveOperatorAccess(
  request: NextRequest,
  allowPasswordChange = false,
): Promise<OperatorAccess> {
  const authorization = request.headers.get("authorization") ?? "";
  const encoded = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
  const user = await getAuthUserFromCookies(decodeAuthCookies(encoded), request.nextUrl.origin);
  if (!user) return { ok: false, reason: "authentication_required" };
  const sql = requireDatabase();
  const [operator] = await sql<OperatorPrincipal[]>`
    select auth_user_id as id, email::text, username::text, account_id as "accountId", status,
      password_change_required as "passwordChangeRequired"
    from app.account_members
    where auth_user_id = ${user.id}
    limit 1
  `;
  if (!operator) return { ok: false, reason: "account_access_denied" };
  if (operator.status === "suspended") return { ok: false, reason: "account_suspended" };
  if (operator.status !== "active" && operator.status !== "invited") {
    return { ok: false, reason: "account_inactive" };
  }
  if (!operatorAccessAllowed(operator, { allowPasswordChange })) {
    return { ok: false, reason: "password_change_required" };
  }
  return { ok: true, operator };
}

export async function requireOperator(request: NextRequest, allowPasswordChange = false): Promise<OperatorPrincipal | null> {
  const access = await resolveOperatorAccess(request, allowPasswordChange);
  return access.ok ? access.operator : null;
}

export function isSameOriginRequest(request: NextRequest) {
  const origin = request.headers.get("origin");
  return !origin || origin === request.nextUrl.origin;
}

export function currentAuthCookies(request: NextRequest) {
  return requestCookies(request);
}

export function bearerAuthCookies(request: NextRequest): AuthCookieMap {
  const authorization = request.headers.get("authorization") ?? "";
  const token = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
  return decodeAuthCookies(token);
}

export function clearAuthCookie(response: NextResponse) {
  response.cookies.set(cookieName, "", { httpOnly: true, secure: process.env.NODE_ENV === "production", sameSite: "lax", path: "/", maxAge: 0 });
  return response;
}
