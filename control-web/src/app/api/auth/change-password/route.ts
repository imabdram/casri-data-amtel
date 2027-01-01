import { NextRequest, NextResponse } from "next/server";
import { isSameOriginRequest, neonAuthRequest, resolveOperatorAccess } from "@/lib/auth";
import { decodeAuthCookies } from "@/lib/auth-cookies.mjs";
import { requireDatabase } from "@/lib/database";
import { managedAuthErrorCode, managedAuthUnavailable } from "@/lib/managed-auth-failures.mjs";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const access = await resolveOperatorAccess(request, true);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const body = await request.json().catch(() => null);
  const currentPassword = typeof body?.currentPassword === "string" ? body.currentPassword : "";
  const newPassword = typeof body?.newPassword === "string" ? body.newPassword : "";
  if (currentPassword.length < 1 || currentPassword.length > 128 || newPassword.length < 10 || newPassword.length > 128 || currentPassword === newPassword) {
    return NextResponse.json({ error: "Choose a different password with at least 10 characters." }, { status: 400 });
  }
  try {
    const cookieName = process.env.CONTROL_SESSION_COOKIE || "casri_control_session";
    const cookies = decodeAuthCookies(request.cookies.get(cookieName)?.value);
    const authResult = await neonAuthRequest("change-password", {
      method: "POST",
      cookies,
      headers: { Origin: request.nextUrl.origin },
      body: { currentPassword, newPassword },
    });
    if (!authResult.ok) {
      const authBody = await authResult.json().catch(() => null);
      if (managedAuthUnavailable(authResult, authBody)) {
        console.error(`[control/auth/change-password] managed-auth unavailable (status ${authResult.status}, code ${managedAuthErrorCode(authBody) || "none"})`);
        return NextResponse.json({ error: "Password change is temporarily unavailable. Try again." }, { status: 503 });
      }
      return NextResponse.json({ error: "The current password is incorrect or the new password was rejected." }, { status: 400 });
    }
    const sql = requireDatabase();
    await sql`update app.account_members set password_change_required = false, status = 'active', updated_at = now() where auth_user_id = ${access.operator.id}`;
    return NextResponse.json({ ok: true }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ error: "Password change failed. Try again." }, { status: 503 });
  }
}
