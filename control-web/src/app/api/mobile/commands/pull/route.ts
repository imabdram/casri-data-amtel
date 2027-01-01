import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

export async function POST(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) {
    const failure = operatorAccessFailureResponse(access.reason, noStore);
    return NextResponse.json(failure.body, { status: failure.status, headers: failure.headers });
  }
  if (access.operator.status !== "active") {
    return NextResponse.json({ code: "account_inactive", error: "Account is not active." }, { status: 403, headers: noStore });
  }
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const limit = Math.min(Math.max(Number(body?.limit ?? 20), 1), 50);
  if (!deviceId) return NextResponse.json({ error: "deviceId required." }, { status: 400, headers: noStore });
  const sql = requireDatabase();

  const [device] = await sql<{ id: string }[]>`
    select id from app.devices where id = ${deviceId}::uuid and account_id = ${access.operator.accountId} and revoked_at is null limit 1
  `;
  if (!device) return NextResponse.json({ code: "device_unavailable", error: "Device not registered or revoked." }, { status: 409, headers: noStore });

  await sql`
    update app.device_commands
    set status = 'EXPIRED', completed_at = now(), updated_at = now(), error_message = coalesce(error_message, 'Expired')
    where account_id = ${access.operator.accountId} and status in ('PENDING','CLAIMED') and expires_at <= now()
  `;

  const commands = await sql<any[]>`
    update app.device_commands
    set status = 'CLAIMED', claimed_at = coalesce(claimed_at, now()), updated_at = now()
    where id in (
      select id from app.device_commands
      where account_id = ${access.operator.accountId}
        and device_id = ${deviceId}::uuid
        and status = 'PENDING'
        and expires_at > now()
      order by created_at asc
      limit ${limit}
    )
    returning id::text, type, payload, expires_at::text, created_at::text, idempotency_key
  `;

  const settingsRows = await sql<{ key: string; value: unknown }[]>`
    select key, value from app.account_settings where account_id = ${access.operator.accountId}
  `;
  const settings: Record<string, unknown> = {};
  for (const r of settingsRows) settings[r.key] = r.value;

  return NextResponse.json({ commands, settings, serverTime: new Date().toISOString() }, { headers: noStore });
}
