import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

// App calls this to mark this device as selected command target (device-local choice).
export async function POST(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) {
    const failure = operatorAccessFailureResponse(access.reason, noStore);
    return NextResponse.json(failure.body, { status: failure.status, headers: failure.headers });
  }
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const makeTarget = body?.isCommandTarget === true;
  if (!deviceId) return NextResponse.json({ error: "deviceId required." }, { status: 400, headers: noStore });
  const sql = requireDatabase();
  const [device] = await sql<{ id: string }[]>`
    select id from app.devices where id = ${deviceId}::uuid and account_id = ${access.operator.accountId} and revoked_at is null limit 1
  `;
  if (!device) return NextResponse.json({ code: "device_unavailable", error: "Device not registered or revoked." }, { status: 409, headers: noStore });

  if (makeTarget) {
    await sql`update app.device_control set is_command_target = false, updated_at = now() where account_id = ${access.operator.accountId}`;
    await sql`
      insert into app.device_control (device_id, account_id, is_command_target, updated_at)
      values (${deviceId}::uuid, ${access.operator.accountId}, true, now())
      on conflict (device_id) do update set account_id = excluded.account_id, is_command_target = true, updated_at = now()
    `;
    await sql`
      insert into app.account_settings (account_id, key, value, updated_by, updated_at)
      values (${access.operator.accountId}, 'command_target_mode', ${JSON.stringify("one")}::jsonb, ${access.operator.id}, now())
      on conflict (account_id, key) do update set value = excluded.value, updated_by = excluded.updated_by, updated_at = now()
    `;
  } else {
    await sql`update app.device_control set is_command_target = false, updated_at = now() where device_id = ${deviceId}::uuid and account_id = ${access.operator.accountId}`;
  }

  return NextResponse.json({ ok: true }, { headers: noStore });
}
