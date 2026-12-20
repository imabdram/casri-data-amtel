import { NextRequest, NextResponse } from "next/server";
import { isSameOriginRequest, requireAdmin } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

type RouteContext = { params: Promise<{ operatorId: string }> };
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const operatorIdPattern = /^[A-Za-z0-9_-]{1,128}$/;

export async function GET(request: NextRequest, context: RouteContext) {
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const { operatorId } = await context.params;
  if (!operatorIdPattern.test(operatorId)) return NextResponse.json({ error: "Invalid operator." }, { status: 400 });

  const sql = requireDatabase();
  const devices = await sql`
    select d.id, d.display_name as "displayName", d.app_version as "appVersion",
      d.amtelsend_ready as "amtelSendReady",
      d.sahal_sms_ready as "sahalSmsReady",
      d.mycash_sms_ready as "mycashSmsReady",
      d.evc_sms_ready as "evcSmsReady",
      d.last_seen_at as "lastSeenAt", d.revoked_at as "revokedAt"
    from app.devices d
    join app.account_members m on m.account_id = d.account_id
    where m.auth_user_id = ${operatorId}
    order by d.created_at desc
  `;
  return NextResponse.json({ devices }, { headers: { "Cache-Control": "no-store" } });
}

export async function DELETE(request: NextRequest, context: RouteContext) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const { operatorId } = await context.params;
  if (!operatorIdPattern.test(operatorId)) return NextResponse.json({ error: "Invalid operator." }, { status: 400 });

  const body = await request.json().catch(() => null) as { deviceId?: unknown } | null;
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  if (!uuidPattern.test(deviceId)) return NextResponse.json({ error: "Invalid device." }, { status: 400 });

  const sql = requireDatabase();
  const [device] = await sql<{ id: string }[]>`
    update app.devices d
    set revoked_at = coalesce(d.revoked_at, now()), updated_at = now()
    from app.account_members m
    where d.id = ${deviceId}
      and d.account_id = m.account_id
      and m.auth_user_id = ${operatorId}
    returning d.id
  `;
  if (!device) return NextResponse.json({ error: "Device not found for this operator." }, { status: 404 });
  return NextResponse.json({ revoked: true }, { headers: { "Cache-Control": "no-store" } });
}

/** Re-authorizes a previously removed device so the operator can register it again. */
export async function PATCH(request: NextRequest, context: RouteContext) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const { operatorId } = await context.params;
  if (!operatorIdPattern.test(operatorId)) return NextResponse.json({ error: "Invalid operator." }, { status: 400 });

  const body = await request.json().catch(() => null) as { deviceId?: unknown } | null;
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  if (!uuidPattern.test(deviceId)) return NextResponse.json({ error: "Invalid device." }, { status: 400 });

  const sql = requireDatabase();
  const [device] = await sql<{ id: string }[]>`
    update app.devices d
    set revoked_at = null, updated_at = now()
    from app.account_members m
    where d.id = ${deviceId}
      and d.account_id = m.account_id
      and m.auth_user_id = ${operatorId}
    returning d.id
  `;
  if (!device) return NextResponse.json({ error: "Device not found for this operator." }, { status: 404 });
  return NextResponse.json({ restored: true }, { headers: { "Cache-Control": "no-store" } });
}
