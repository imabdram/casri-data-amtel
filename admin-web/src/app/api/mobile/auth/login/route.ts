import { NextRequest, NextResponse } from "next/server";
import { cookieMapFromAuthResponse, lookupAuthUserFromCookies, neonAuthRequest, encodeAuthCookies } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import {
  LOGIN_ATTEMPT_WINDOW_MINUTES,
  loginAttemptBlocked,
  loginAttemptKeys,
} from "@/lib/login-attempts.mjs";
import { managedAuthErrorCode, managedAuthUnavailable } from "@/lib/managed-auth-failures.mjs";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };

export async function POST(request: NextRequest) {
  const body = await request.json().catch(() => null);
  const identifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!identifier || identifier.length > 254 || !password || password.length > 1024) {
    return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: noStore });
  }
  try {
    const sql = requireDatabase();
    const { identifierKey, ipKey } = loginAttemptKeys(
      identifier,
      request.headers.get("x-real-ip") ?? "unknown",
      process.env.AUTH_RATE_LIMIT_SECRET,
    );
    // Same insert-first throttle as the admin sign-in; this endpoint previously had none.
    const [attempt] = await sql<{ id: string }[]>`
      insert into app.auth_login_attempts (identifier_fingerprint, ip_fingerprint, succeeded)
      values (${identifierKey}, ${ipKey}, false)
      returning id
    `;
    const [recent] = await sql<{ count: number }[]>`
      select count(*)::int as count from app.auth_login_attempts
      where identifier_fingerprint = ${identifierKey} and ip_fingerprint = ${ipKey}
        and succeeded = false
        and attempted_at > now() - (${LOGIN_ATTEMPT_WINDOW_MINUTES}::text || ' minutes')::interval
    `;
    if (loginAttemptBlocked(recent.count)) {
      await sql`delete from app.auth_login_attempts where id = ${attempt.id}`;
      return NextResponse.json(
        { code: "auth_unavailable", error: "Too many sign-in attempts. Try again later." },
        { status: 429, headers: noStore }
      );
    }

    let credentialAccepted = false;
    try {
      // Look the member up regardless of status so a valid password can be followed by a
      // precise "suspended" message. Wrong credentials still get the generic error.
      const [member] = await sql<{ auth_user_id: string; email: string; username: string; account_id: string; status: string; password_change_required: boolean }[]>`
        select auth_user_id, email::text as email, username::text as username, account_id, status, password_change_required
        from app.account_members
        where (email = ${identifier} or username = ${identifier})
        limit 1
      `;
      if (!member) return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: noStore });

      // Server-to-server sign-in with no forwarded session cookies: do not send the website's
      // Origin, so a mismatch between Vercel and Neon Auth trusted origins cannot turn a valid
      // first sign-in into a false "wrong username/email or password" 401. Browser CSRF checks
      // still protect /api/mobile/auth/login via isSameOriginRequest.
      const authResponse = await neonAuthRequest("sign-in/email", {
        method: "POST",
        headers: {
          "x-forwarded-for": request.headers.get("x-real-ip") ?? "",
          Origin: request.nextUrl.origin,
        },
        body: { email: member.email, password, rememberMe: true },
      });
      const authBody = await authResponse.json().catch(() => null);
      if (managedAuthUnavailable(authResponse, authBody)) {
        const upstreamCode = managedAuthErrorCode(authBody) || "none";
        console.error(`[mobile/auth/login] managed-auth sign-in unavailable (status ${authResponse.status}, code ${upstreamCode})`);
        await sql`delete from app.auth_login_attempts where id = ${attempt.id}`;
        return NextResponse.json(
          {
            code: "auth_unavailable",
            error: `Online sign-in is temporarily unavailable. (${authResponse.status}/${upstreamCode})`,
          },
          { status: 503, headers: noStore }
        );
      }
      const cookies = cookieMapFromAuthResponse(authResponse);
      // Prefer the user returned by the sign-in response itself. This avoids a second
      // cookie-authenticated get-session call whose Origin handling can make a valid
      // sign-in look unavailable.
      const authUser = authBody?.user;
      let user: { id: string; email: string; name?: string } | null = null;
      if (
        authUser &&
        typeof authUser.id === "string" &&
        typeof authUser.email === "string"
      ) {
        user = {
          id: authUser.id,
          email: authUser.email,
          name: typeof authUser.name === "string" ? authUser.name : undefined,
        };
      } else {
        const lookup = await lookupAuthUserFromCookies(cookies, request.nextUrl.origin);
        if (lookup.unavailable) {
          await sql`delete from app.auth_login_attempts where id = ${attempt.id}`;
          return NextResponse.json({ code: "auth_unavailable", error: "Online sign-in is temporarily unavailable. (session-lookup)" }, { status: 503, headers: noStore });
        }
        user = lookup.user;
      }
      if (!user || user.id !== member.auth_user_id) {
        return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: noStore });
      }
      // The password was correct even if the account is later refused, so it does not
      // count as a failed guess.
      credentialAccepted = true;
      if (member.status === "suspended") {
        return NextResponse.json({ code: "account_suspended", error: "This account is suspended. Contact an administrator." }, { status: 403, headers: noStore });
      }
      if (member.status !== "active" && member.status !== "invited") {
        return NextResponse.json({ code: "account_inactive", error: "This account is not active yet." }, { status: 403, headers: noStore });
      }
      if (!member.password_change_required && member.status === "invited") {
        await sql`update app.account_members set status = 'active', updated_at = now() where auth_user_id = ${user.id}`;
      }
      return NextResponse.json({
        sessionCookies: encodeAuthCookies(cookies),
        accountId: member.account_id,
        username: member.username,
        email: member.email,
        fullName: user.name?.trim() || member.username,
        passwordChangeRequired: member.password_change_required,
      }, { headers: noStore });
    } finally {
      // Never let attempt bookkeeping change the sign-in result.
      await sql`update app.auth_login_attempts set succeeded = ${credentialAccepted} where id = ${attempt.id}`
        .catch(() => undefined);
      await sql`delete from app.auth_login_attempts where attempted_at < now() - interval '1 day'`
        .catch(() => undefined);
    }
  } catch {
    return NextResponse.json({ code: "auth_unavailable", error: "Online sign-in is temporarily unavailable." }, { status: 503, headers: noStore });
  }
}
