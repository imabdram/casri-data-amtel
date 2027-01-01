import { NextRequest, NextResponse } from "next/server";
import { getAuthUser, resolveOperatorAccess } from "@/lib/auth";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request, true);
  if (!access.ok) return NextResponse.json({ authenticated: false }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const user = await getAuthUser(request);
  return NextResponse.json({
    authenticated: true,
    username: access.operator.username,
    email: user?.email,
    accountId: access.operator.accountId,
    passwordChangeRequired: access.operator.passwordChangeRequired,
  }, { headers: { "Cache-Control": "no-store" } });
}
