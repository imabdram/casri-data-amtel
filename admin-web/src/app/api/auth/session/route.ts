import { NextRequest, NextResponse } from "next/server";
import { getAuthUser, requireAdmin } from "@/lib/auth";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const admin = await requireAdmin(request, true);
  if (!admin) return NextResponse.json({ authenticated: false }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const user = await getAuthUser(request);
  return NextResponse.json({ authenticated: true, username: admin.username, email: user?.email, passwordChangeRequired: admin.passwordChangeRequired }, { headers: { "Cache-Control": "no-store" } });
}
