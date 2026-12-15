import { NextRequest, NextResponse } from "next/server";
import { requireAdmin } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const sql = requireDatabase();
  const [accounts] = await sql<{ total: number; active: number; suspended: number }[]>`
    select count(*)::int as total,
      count(*) filter (where status = 'active')::int as active,
      count(*) filter (where status = 'suspended')::int as suspended
    from app.accounts
  `;
  const [devices] = await sql<{ active: number }[]>`
    select count(*)::int as active from app.devices where revoked_at is null
  `;
  return NextResponse.json({ accounts, activeDevices: devices.active }, { headers: { "Cache-Control": "no-store" } });
}
