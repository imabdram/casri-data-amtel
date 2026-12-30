import { NextRequest, NextResponse } from "next/server";
import { bearerAuthCookies, isSameOriginRequest, neonAuthRequest, resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { managedAuthErrorCode, managedAuthUnavailable } from "@/lib/managed-auth-failures.mjs";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const access = await resolveOperatorAccess(request, true);
  if (!access.ok) {
    const failure = operatorAccessFailureResponse(access.reason, { "Cache-Control": "no-store" });
    return NextResponse.json(failure.body, { status: failure.status, headers: failure.headers });
  }
  const operator = access.operator;
  const body = await request.json().catch(() => null);
  const currentPassword = typeof body?.currentPassword === "string" ? body.currentPassword : "";
  const newPassword = typeof body?.newPassword === "string" ? body.newPassword : "";
  if (currentPassword.length < 1 || currentPassword.length > 128 || newPassword.length < 10 || newPassword.length > 128 || currentPassword === newPassword) {
    return NextResponse.json({ error: "Choose a different password with at least 10 characters." }, { status: 400 });
  }
  try {
    const authResult = await neonAuthRequest("change-password", {
      method: "POST",
      cookies: bearerAuthCookies(request),
      headers: { Origin: request.nextUrl.origin },
      body: { currentPassword, newPassword },
    });
    if (!authResult.ok) {
      const authBody = await authResult.json().catch(() => null);
      if (managedAuthUnavailable(authResult, authBody)) {
        console.error(`[mobile/auth/change-password] managed-auth unavailable (status ${authResult.status}, code ${managedAuthErrorCode(authBody) || "none"})`);
        return NextResponse.json({ error: "Password change is temporarily unavailable. Try again." }, { status: 503 });
      }
      return NextResponse.json({ error: "The current password is incorrect or the new password was rejected." }, { status: 400 });
    }
    const sql = requireDatabase();
    await sql`update app.account_members set password_change_required = false, status = 'active', updated_at = now() where auth_user_id = ${operator.id}`;
    return NextResponse.json({ ok: true }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ error: "Password change failed. Try again." }, { status: 503 });
  }
}
