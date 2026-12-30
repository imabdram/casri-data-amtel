import { NextRequest, NextResponse } from "next/server";
import { requireDatabase } from "@/lib/database";
import {
  authCookieHeader,
  decodeAuthCookies,
  encodeAuthCookies,
} from "@/lib/auth-cookies.mjs";
import { managedAuthUnavailable } from "@/lib/managed-auth-failures.mjs";
import { operatorAccessFailure } from "@/lib/operator-access.mjs";
import { isSameOrigin } from "@/lib/request-guards.mjs";

export { authCookieHeader, decodeAuthCookies, encodeAuthCookies };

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

export type AuthLookup = { user: AuthUser | null; unavailable: boolean };

/**
 * Like getAuthUserFromCookies, but tells an expired session apart from an auth-service
 * outage: a 401/403 means sign in again, while a timeout or 5xx means retry later.
 */
export async function lookupAuthUserFromCookies(
  cookies: AuthCookieMap,
  origin?: string,
): Promise<AuthLookup> {
  if (!Object.keys(cookies).length) return { user: null, unavailable: false };
  try {
    // Server-to-server session lookup must not send the website Origin: an origin
    // that Neon Auth does not trust turns a valid sign-in into an unavailable
    // session (403) and blocks every operator from logging in.
    const response = await neonAuthRequest("get-session", { cookies });
    if (!response.ok) {
      const body = await response.json().catch(() => null);
      // A 403 from Managed Better Auth means a rejected origin / provider policy, not an
      // expired session; telling the phone to sign in again only leads to a false 401.
      return {
        user: null,
        unavailable: managedAuthUnavailable(response, body) || (response.status !== 401 && response.status !== 403),
      };
    }
    const json = await response.json();
    const user = json?.user;
    if (typeof user?.id !== "string" || typeof user?.email !== "string") {
      return { user: null, unavailable: false };
    }
    return {
      unavailable: false,
      user: {
        id: user.id,
        email: user.email,
        name: typeof user.name === "string" ? user.name : undefined,
        emailVerified: user.emailVerified === true,
      },
    };
  } catch {
    return { user: null, unavailable: true };
  }
}

export async function getAuthUserFromCookies(cookies: AuthCookieMap, origin?: string): Promise<AuthUser | null> {
  return (await lookupAuthUserFromCookies(cookies, origin)).user;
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
  | "auth_unavailable"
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
  const lookup = await lookupAuthUserFromCookies(decodeAuthCookies(encoded), request.nextUrl.origin);
  if (lookup.unavailable) return { ok: false, reason: "auth_unavailable" };
  const user = lookup.user;
  if (!user) return { ok: false, reason: "authentication_required" };
  const sql = requireDatabase();
  const [operator] = await sql<OperatorPrincipal[]>`
    select auth_user_id as id, email::text, username::text, account_id as "accountId", status,
      password_change_required as "passwordChangeRequired"
    from app.account_members
    where auth_user_id = ${user.id}
    limit 1
  `;
  const failure = operatorAccessFailure(operator, { allowPasswordChange });
  if (failure) return { ok: false, reason: failure as OperatorAccessFailure };
  return { ok: true, operator };
}

export async function requireOperator(request: NextRequest, allowPasswordChange = false): Promise<OperatorPrincipal | null> {
  const access = await resolveOperatorAccess(request, allowPasswordChange);
  return access.ok ? access.operator : null;
}

export function isSameOriginRequest(request: NextRequest) {
  return isSameOrigin(request.headers.get("origin"), request.nextUrl.origin);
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
