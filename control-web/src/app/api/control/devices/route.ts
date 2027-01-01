import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { isSameOrigin } from "@/lib/request-guards.mjs";
import { isUuid } from "@/lib/control-commands.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const sql = requireDatabase();
  const devices = await sql<any[]>`
    select d.id::text, d.display_name, d.app_version, d.last_seen_at::text, d.revoked_at::text,
      coalesce(c.is_command_target, false) as is_command_target
    from app.devices d
    left join app.device_control c on c.device_id = d.id
    where d.account_id = ${access.operator.accountId}
    order by d.revoked_at is not null, c.is_command_target desc, coalesce(d.last_seen_at, d.created_at) desc
  `;
  return NextResponse.json({ devices }, { headers: noStore });
}

// Set command target device. mode: "one" (deviceId required) | "all_safe" | "auto" (fallback last login)
export async function POST(request: NextRequest) {
  if (!isSameOrigin(request.headers.get("origin"), request.nextUrl.origin)) return NextResponse.json({ error: "Request rejected." }, { status: 403, headers: noStore });
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const body = await request.json().catch(() => null);
  const mode = body?.mode;
  const deviceId = body?.deviceId;
  const sql = requireDatabase();

  await sql`update app.device_control set is_command_target = false, updated_at = now() where account_id = ${access.operator.accountId}`;

  if (mode === "auto") {
    return NextResponse.json({ ok: true, mode: "auto" }, { headers: noStore });
  }
  if (mode === "all_safe") {
    // mark no specific target; UI interprets as "all devices" for safe commands. Store sentinel by not setting any target and a setting row.
    await sql`
      insert into app.account_settings (account_id, key, value, updated_by, updated_at)
      values (${access.operator.accountId}, 'command_target_mode', ${JSON.stringify("all_safe")}::jsonb, ${access.operator.id}, now())
      on conflict (account_id, key) do update set value = excluded.value, updated_by = excluded.updated_by, updated_at = now()
    `;
    return NextResponse.json({ ok: true, mode: "all_safe" }, { headers: noStore });
  }
  if (mode === "one" && isUuid(deviceId)) {
    const [device] = await sql<{ id: string }[]>`
      select id from app.devices where id = ${deviceId} and account_id = ${access.operator.accountId} and revoked_at is null limit 1
    `;
    if (!device) return NextResponse.json({ error: "Device not found." }, { status: 404, headers: noStore });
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
    return NextResponse.json({ ok: true, mode: "one", deviceId }, { headers: noStore });
  }
  return NextResponse.json({ error: "Invalid target selection." }, { status: 400, headers: noStore });
}
