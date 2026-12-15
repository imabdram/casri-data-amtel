import { createHmac } from "node:crypto";
import { NextRequest, NextResponse } from "next/server";
import {
  attachAuthCookies,
  cookieMapFromAuthResponse,
  getAuthUserFromCookies,
  isSameOriginRequest,
  neonAuthRequest,
} from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

function fingerprint(value: string) {
  const secret = process.env.AUTH_RATE_LIMIT_SECRET;
  if (!secret) throw new Error("AUTH_RATE_LIMIT_SECRET is not configured.");
  return createHmac("sha256", secret).update(value.trim().toLowerCase()).digest("hex");
}

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const body = await request.json().catch(() => null);
  const identifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!identifier || identifier.length > 254 || !password || password.length > 1024) {
    return NextResponse.json({ error: "Enter your username or email and password." }, { status: 400 });
  }

  const sql = requireDatabase();
  const identifierKey = fingerprint(identifier);
  const ipKey = fingerprint(request.headers.get("x-real-ip") ?? "unknown");
  const [recent] = await sql<{ count: number }[]>`
    select count(*)::int as count from app.auth_login_attempts
    where identifier_fingerprint = ${identifierKey} and ip_fingerprint = ${ipKey}
      and succeeded = false and attempted_at > now() - interval '15 minutes'
  `;
  if (recent.count >= 8) return NextResponse.json({ error: "Sign-in is temporarily unavailable. Try again later." }, { status: 429 });

  const [admin] = await sql<{ auth_user_id: string; email: string; password_change_required: boolean }[]>`
    select auth_user_id, email::text as email, password_change_required from app.admin_users
    where is_active = true and (email = ${identifier} or username = ${identifier}) limit 1
  `;

  let signedIn = false;
  let cookies: ReturnType<typeof cookieMapFromAuthResponse> = {};
  if (admin) {
    try {
      const result = await neonAuthRequest("sign-in/email", {
        method: "POST",
        headers: { "x-forwarded-for": request.headers.get("x-real-ip") ?? "", Origin: request.nextUrl.origin },
        body: { email: admin.email, password, rememberMe: true },
      });
      cookies = cookieMapFromAuthResponse(result);
      const user = result.ok ? await getAuthUserFromCookies(cookies, request.nextUrl.origin) : null;
      signedIn = Boolean(user && user.id === admin.auth_user_id);
    } catch {
      signedIn = false;
    }
  }

  await sql`
    insert into app.auth_login_attempts (identifier_fingerprint, ip_fingerprint, succeeded)
    values (${identifierKey}, ${ipKey}, ${signedIn})
  `;
  await sql`delete from app.auth_login_attempts where attempted_at < now() - interval '1 day'`;

  if (!signedIn) return NextResponse.json({ error: "The username/email or password is incorrect." }, { status: 401 });
  const response = NextResponse.json({ ok: true, passwordChangeRequired: admin?.password_change_required ?? false }, { headers: { "Cache-Control": "no-store" } });
  return attachAuthCookies(response, cookies);
}
