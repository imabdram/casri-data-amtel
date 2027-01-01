import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const sql = requireDatabase();
  const accountId = access.operator.accountId;

  const devicesRows = await sql<{ active: number; total: number }[]>`
    select count(*) filter (where revoked_at is null)::int as active, count(*)::int as total
    from app.devices where account_id = ${accountId}
  `;
  const eventsRows = await sql<{ total: number; latest: string | null }[]>`
    select count(*)::int as total, max(created_at)::text as latest
    from app.sync_events where account_id = ${accountId}
  `;
  const entityCounts = await sql<{ entity_type: string; count: number }[]>`
    select entity_type, count(*)::int as count
    from (
      select distinct on (entity_type, entity_id) entity_type, entity_id, operation, payload
      from app.sync_events
      where account_id = ${accountId}
      order by entity_type, entity_id, entity_version desc, sequence desc
    ) latest
    where operation = 'upsert'
      and not (
        entity_type = 'unknown_payment'
        and coalesce(payload->>'isDismissed', 'false') = 'true'
      )
      and not (
        entity_type = 'customer'
        and coalesce(payload->>'deleted', 'false') = 'true'
      )
    group by entity_type
    order by entity_type
  `;
  const recent = await sql<{ sequence: number; entity_type: string; operation: string; entity_id: string; entity_version: number; created_at: string; device_id: string | null }[]>`
    select sequence::int, entity_type, operation, entity_id::text, entity_version::int, created_at::text, device_id::text
    from app.sync_events where account_id = ${accountId}
    order by sequence desc limit 20
  `;

  const counts: Record<string, number> = {};
  for (const row of entityCounts) counts[row.entity_type] = row.count;

  return NextResponse.json({
    accountId,
    devices: devicesRows[0] ?? { active: 0, total: 0 },
    sync: { totalEvents: eventsRows[0]?.total ?? 0, latestEventAt: eventsRows[0]?.latest ?? null },
    counts,
    recentEvents: recent,
  }, { headers: { "Cache-Control": "no-store" } });
}
