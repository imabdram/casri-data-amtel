import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { isSameOrigin } from "@/lib/request-guards.mjs";
import { ALL_COMMAND_TYPES, MONEY_COMMAND_TYPES, MONEY_COMMAND_TTL_MS, SAFE_COMMAND_TTL_MS, isUuid, validateCommandPayload } from "@/lib/control-commands.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

async function resolveTargetDevice(sql: any, accountId: string, type: string, requestedDeviceId?: string | null) {
  // Money commands: one device only.
  const money = MONEY_COMMAND_TYPES.has(type);
  if (requestedDeviceId) {
    if (!isUuid(requestedDeviceId)) return { error: "Invalid device." };
    const [d] = await sql`select id::text as id from app.devices where id = ${requestedDeviceId}::uuid and account_id = ${accountId} and revoked_at is null limit 1`;
    if (!d) return { error: "Target device not found." };
    return { deviceId: d.id };
  }

  const [setting] = await sql`select value from app.account_settings where account_id = ${accountId} and key = 'command_target_mode' limit 1`;
  const mode = setting?.value === 'all_safe' || setting?.value === '"all_safe"' ? 'all_safe' : 'one';

  const [selected] = await sql`
    select d.id::text as id
    from app.device_control c join app.devices d on d.id = c.device_id
    where c.account_id = ${accountId} and c.is_command_target = true and d.revoked_at is null
    order by c.updated_at desc limit 1
  `;
  if (selected?.id) return { deviceId: selected.id };

  // fallback: last login active device => use most recently seen active device as proxy (best available without login timestamp table)
  const [last] = await sql`
    select id::text as id from app.devices
    where account_id = ${accountId} and revoked_at is null
    order by coalesce(last_seen_at, created_at) desc limit 1
  `;
  if (money) {
    if (!last?.id) return { error: "No active device to run this money command." };
    return { deviceId: last.id };
  }

  // safe commands
  if (mode === 'all_safe') return { deviceId: null, allSafe: true };
  if (!last?.id) return { error: "No active device found." };
  return { deviceId: last.id };
}

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const sql = requireDatabase();
  const rows = await sql<any[]>`
    select id::text, device_id::text, type, payload, status, created_by_username, idempotency_key,
      expires_at::text, claimed_at::text, completed_at::text, result, error_message, created_at::text, updated_at::text
    from app.device_commands
    where account_id = ${access.operator.accountId}
    order by created_at desc limit 100
  `;
  return NextResponse.json({ commands: rows }, { headers: noStore });
}

export async function POST(request: NextRequest) {
  if (!isSameOrigin(request.headers.get("origin"), request.nextUrl.origin)) return NextResponse.json({ error: "Request rejected." }, { status: 403, headers: noStore });
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const body = await request.json().catch(() => null);
  const type = typeof body?.type === "string" ? body.type : "";
  if (!ALL_COMMAND_TYPES.has(type)) return NextResponse.json({ error: "Unsupported command type." }, { status: 400, headers: noStore });
  const payloadCheck = validateCommandPayload(type, body?.payload ?? {});
  if (!payloadCheck.ok) return NextResponse.json({ error: payloadCheck.error }, { status: 400, headers: noStore });
  const idempotencyKey = typeof body?.idempotencyKey === "string" && body.idempotencyKey.length >= 8 && body.idempotencyKey.length <= 128
    ? body.idempotencyKey : crypto.randomUUID();
  const sql = requireDatabase();
  const target = await resolveTargetDevice(sql, access.operator.accountId, type, body?.deviceId ?? null);
  if (target.error) return NextResponse.json({ error: target.error }, { status: 400, headers: noStore });

  const ttl = MONEY_COMMAND_TYPES.has(type) ? MONEY_COMMAND_TTL_MS : SAFE_COMMAND_TTL_MS;
  const expiresAt = new Date(Date.now() + ttl).toISOString();

  // For "all_safe" safe commands, create one command per active device.
  let deviceIds: (string | null)[] = [target.deviceId ?? null];
  if (target.allSafe) {
    const devs = await sql<{ id: string }[]>`select id::text as id from app.devices where account_id = ${access.operator.accountId} and revoked_at is null`;
    deviceIds = devs.map((d) => d.id);
    if (deviceIds.length === 0) return NextResponse.json({ error: "No active devices." }, { status: 400, headers: noStore });
  }

  const created: any[] = [];
  for (let i = 0; i < deviceIds.length; i++) {
    const deviceId = deviceIds[i];
    const key = deviceIds.length === 1 ? idempotencyKey : `${idempotencyKey}:${deviceId}`;
    const [row] = await sql<any[]>`
      insert into app.device_commands (account_id, device_id, type, payload, status, created_by, created_by_username, idempotency_key, expires_at)
      values (${access.operator.accountId}, ${deviceId}::uuid, ${type}, ${JSON.stringify(payloadCheck.value)}::jsonb, 'PENDING', ${access.operator.id}, ${access.operator.username}, ${key}, ${expiresAt}::timestamptz)
      on conflict (account_id, idempotency_key) do update set updated_at = now()
      returning id::text, device_id::text, type, status, expires_at::text, created_at::text
    `;
    created.push(row);
  }

  return NextResponse.json({ ok: true, commands: created }, { headers: noStore });
}
