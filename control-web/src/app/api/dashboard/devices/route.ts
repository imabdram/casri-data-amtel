import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: { "Cache-Control": "no-store" } });
  const sql = requireDatabase();
  const devices = await sql<{
    id: string; display_name: string; app_version: string; last_seen_at: string | null; revoked_at: string | null; created_at: string;
    amtelsend_ready: boolean; sahal_sms_ready: boolean; mycash_sms_ready: boolean; evc_sms_ready: boolean;
  }[]>`
    select id::text, display_name, app_version, last_seen_at::text, revoked_at::text, created_at::text,
      amtelsend_ready, sahal_sms_ready, mycash_sms_ready, evc_sms_ready
    from app.devices where account_id = ${access.operator.accountId}
    order by revoked_at is not null, coalesce(last_seen_at, created_at) desc
  `;
  return NextResponse.json({ devices }, { headers: { "Cache-Control": "no-store" } });
}
