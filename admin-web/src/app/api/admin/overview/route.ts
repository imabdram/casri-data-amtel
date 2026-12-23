import { NextRequest, NextResponse } from "next/server";
import { requireAdmin } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const sql = requireDatabase();
  const [accounts] = await sql<{ total: number; active: number }[]>`
    select
      -- The card is labelled "Total operators", so count members, not accounts.
      (select count(*)::int from app.account_members) as total,
      count(*) filter (
        where exists (
          select 1 from app.account_members m
          where m.account_id = a.id and m.status = 'active'
        )
      )::int as active
    from app.accounts a
  `;
  const [devices] = await sql<{ active: number }[]>`
    select count(*)::int as active from app.devices where revoked_at is null
  `;
  return NextResponse.json({ accounts, activeDevices: devices.active }, { headers: { "Cache-Control": "no-store" } });
}
