import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

const ALLOWED = new Set(["customer", "transaction", "unknown_payment", "external_recharge", "ignored_number", "amtel_sales_event"]);

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const type = request.nextUrl.searchParams.get("type") || "customer";
  if (!ALLOWED.has(type)) return NextResponse.json({ error: "Invalid type." }, { status: 400 });
  const limit = Math.min(Math.max(Number(request.nextUrl.searchParams.get("limit") || 100), 1), 200);
  const sql = requireDatabase();
  const rows = await sql<{ entity_id: string; entity_version: number; operation: string; sequence: number; created_at: string; payload: unknown }[]>`
    select distinct on (entity_id) entity_id::text, entity_version::int, operation, sequence::int, created_at::text, payload
    from app.sync_events
    where account_id = ${access.operator.accountId} and entity_type = ${type}
    order by entity_id, entity_version desc, sequence desc
  `;
  const items = rows
    .filter((r) => r.operation === "upsert" && r.payload)
    .sort((a, b) => b.entity_version - a.entity_version || b.sequence - a.sequence)
    .slice(0, limit)
    .map((r) => ({ id: r.entity_id, version: r.entity_version, updatedAt: r.created_at, ...(typeof r.payload === "object" && r.payload ? r.payload as Record<string, unknown> : {}) }));
  return NextResponse.json({ type, count: items.length, items }, { headers: { "Cache-Control": "no-store" } });
}
