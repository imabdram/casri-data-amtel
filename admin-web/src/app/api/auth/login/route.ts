import { NextRequest, NextResponse } from "next/server";
import {
  attachAuthCookies,
  cookieMapFromAuthResponse,
  lookupAuthUserFromCookies,
  isSameOriginRequest,
  neonAuthRequest,
} from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import {
  LOGIN_ATTEMPT_WINDOW_MINUTES,
  loginAttemptBlocked,
  loginAttemptKeys,
} from "@/lib/login-attempts.mjs";
import { managedAuthErrorCode, managedAuthUnavailable } from "@/lib/managed-auth-failures.mjs";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const body = await request.json().catch(() => null);
  const identifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!identifier || identifier.length > 254 || !password || password.length > 1024) {
    return NextResponse.json({ error: "Enter your username or email and password." }, { status: 400 });
  }

  const sql = requireDatabase();
  const { identifierKey, ipKey } = loginAttemptKeys(
    identifier,
    request.headers.get("x-real-ip") ?? "unknown",
    process.env.AUTH_RATE_LIMIT_SECRET,
  );

  // Reserve the attempt before counting: parallel guesses then see each other and cannot
  // all slip under the limit between a check and an insert.
  const [attempt] = await sql<{ id: string }[]>`
    insert into app.auth_login_attempts (identifier_fingerprint, ip_fingerprint, succeeded)
    values (${identifierKey}, ${ipKey}, false)
    returning id
  `;
  const [recent] = await sql<{ count: number }[]>`
    select count(*)::int as count from app.auth_login_attempts
    where identifier_fingerprint = ${identifierKey} and ip_fingerprint = ${ipKey}
      and succeeded = false and attempted_at > now() - (${LOGIN_ATTEMPT_WINDOW_MINUTES}::text || ' minutes')::interval
  `;
  if (loginAttemptBlocked(recent.count)) {
    // A blocked request must not extend the lockout window.
    await sql`delete from app.auth_login_attempts where id = ${attempt.id}`;
    return NextResponse.json({ error: "Sign-in is temporarily unavailable. Try again later." }, { status: 429 });
  }

  const [admin] = await sql<{ auth_user_id: string; email: string; password_change_required: boolean }[]>`
    select auth_user_id, email::text as email, password_change_required from app.admin_users
    where is_active = true and (email = ${identifier} or username = ${identifier}) limit 1
  `;

  let signedIn = false;
  let unavailable = false;
  let cookies: ReturnType<typeof cookieMapFromAuthResponse> = {};
  if (admin) {
    try {
      // Server-to-server sign-in without forwarded cookies; the browser request itself is
      // protected by isSameOriginRequest, so do not subject this call to Neon Auth's origin
      // allowlist (which is enforced on cookie-authenticated admin calls).
      const result = await neonAuthRequest("sign-in/email", {
        method: "POST",
        headers: { "x-forwarded-for": request.headers.get("x-real-ip") ?? "" },
        body: { email: admin.email, password, rememberMe: true },
      });
      const authBody = await result.json().catch(() => null);
      if (managedAuthUnavailable(result, authBody)) {
        console.error(`[auth/login] managed-auth sign-in unavailable (status ${result.status}, code ${managedAuthErrorCode(authBody) || "none"})`);
        unavailable = true;
      } else {
        cookies = cookieMapFromAuthResponse(result);
        const lookup = result.ok
          ? await lookupAuthUserFromCookies(cookies, request.nextUrl.origin)
          : { user: null, unavailable: false };
        if (lookup.unavailable) unavailable = true;
        else signedIn = Boolean(lookup.user && lookup.user.id === admin.auth_user_id);
      }
    } catch {
      unavailable = true;
    }
  }

  if (unavailable) {
    // An upstream outage or origin rejection must not consume the failed-login budget.
    await sql`delete from app.auth_login_attempts where id = ${attempt.id}`;
    return NextResponse.json({ error: "Sign-in is temporarily unavailable. Check the managed-auth configuration." }, { status: 503 });
  }
  await sql`update app.auth_login_attempts set succeeded = ${signedIn} where id = ${attempt.id}`;
  await sql`delete from app.auth_login_attempts where attempted_at < now() - interval '1 day'`;

  if (!signedIn) return NextResponse.json({ error: "The username/email or password is incorrect." }, { status: 401 });
  const response = NextResponse.json({ ok: true, passwordChangeRequired: admin?.password_change_required ?? false }, { headers: { "Cache-Control": "no-store" } });
  return attachAuthCookies(response, cookies);
}
