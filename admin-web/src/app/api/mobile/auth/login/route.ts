import { NextRequest, NextResponse } from "next/server";
import { cookieMapFromAuthResponse, getAuthUserFromCookies, neonAuthRequest, encodeAuthCookies } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  const body = await request.json().catch(() => null);
  const identifier = typeof body?.identifier === "string" ? body.identifier.trim() : "";
  const password = typeof body?.password === "string" ? body.password : "";
  if (!identifier || identifier.length > 254 || !password || password.length > 1024) {
    return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: { "Cache-Control": "no-store" } });
  }
  try {
    const sql = requireDatabase();
    // Look the member up regardless of status so a valid password can be followed by a
    // precise "suspended" message. Wrong credentials still get the generic error.
    const [member] = await sql<{ auth_user_id: string; email: string; username: string; account_id: string; status: string; password_change_required: boolean }[]>`
      select auth_user_id, email::text as email, username::text as username, account_id, status, password_change_required
      from app.account_members
      where (email = ${identifier} or username = ${identifier})
      limit 1
    `;
    if (!member) return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: { "Cache-Control": "no-store" } });

    const authResponse = await neonAuthRequest("sign-in/email", {
      method: "POST",
      headers: { "x-forwarded-for": request.headers.get("x-real-ip") ?? "", Origin: request.nextUrl.origin },
      body: { email: member.email, password, rememberMe: true },
    });
    const cookies = cookieMapFromAuthResponse(authResponse);
    const user = authResponse.ok ? await getAuthUserFromCookies(cookies, request.nextUrl.origin) : null;
    if (!user || user.id !== member.auth_user_id) {
      return NextResponse.json({ code: "authentication_required", error: "The username/email or password is incorrect." }, { status: 401, headers: { "Cache-Control": "no-store" } });
    }
    if (member.status === "suspended") {
      return NextResponse.json({ code: "account_suspended", error: "This account is suspended. Contact an administrator." }, { status: 403, headers: { "Cache-Control": "no-store" } });
    }
    if (member.status !== "active" && member.status !== "invited") {
      return NextResponse.json({ code: "account_inactive", error: "This account is not active yet." }, { status: 403, headers: { "Cache-Control": "no-store" } });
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
    }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ code: "auth_unavailable", error: "Online sign-in is temporarily unavailable." }, { status: 503, headers: { "Cache-Control": "no-store" } });
  }
}
