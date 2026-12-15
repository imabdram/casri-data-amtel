import { NextRequest, NextResponse } from "next/server";
import { requireOperator } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";
const customerFields = new Set(["name", "payingNumber", "payingNumber2", "rechargeNumber", "plan", "isEnabled", "createdAt"]);
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function validCustomerPayload(value: unknown): value is Record<string, unknown> {
  if (!value || typeof value !== "object" || Array.isArray(value)) return false;
  const payload = value as Record<string, unknown>;
  if (Object.keys(payload).some((key) => !customerFields.has(key))) return false;
  return typeof payload.name === "string" && payload.name.length <= 100
    && typeof payload.payingNumber === "string" && payload.payingNumber.length <= 32
    && (payload.payingNumber2 === null || payload.payingNumber2 === undefined || (typeof payload.payingNumber2 === "string" && payload.payingNumber2.length <= 32))
    && typeof payload.rechargeNumber === "string" && payload.rechargeNumber.length <= 32
    && typeof payload.plan === "string" && payload.plan.length <= 40
    && typeof payload.isEnabled === "boolean"
    && typeof payload.createdAt === "number";
}

export async function POST(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401 });
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const cursor = Number.isSafeInteger(body?.cursor) && body.cursor >= 0 ? body.cursor : 0;
  const events = Array.isArray(body?.events) ? body.events : [];
  if (!uuidPattern.test(deviceId) || events.length > 100) return NextResponse.json({ error: "Invalid sync batch." }, { status: 400 });
  for (const event of events) {
    if (!uuidPattern.test(event?.eventId ?? "") || !uuidPattern.test(event?.entityId ?? "")
      || event?.entityType !== "customer" || !["upsert", "delete"].includes(event?.operation)
      || !Number.isSafeInteger(event?.entityVersion) || event.entityVersion < 1
      || (event.operation === "upsert" && !validCustomerPayload(event.payload))
      || (event.operation === "delete" && event.payload != null)) {
      return NextResponse.json({ error: "The sync batch contains an unsupported or invalid event." }, { status: 400 });
    }
  }

  const sql = requireDatabase();
  try {
    const result = await sql.begin(async (tx) => {
      const [device] = await tx<{ id: string }[]>`
        select id from app.devices where id = ${deviceId} and account_id = ${operator.accountId} and revoked_at is null for update
      `;
      if (!device) throw new Error("Device is not registered.");

      for (const event of events) {
        await tx`
          insert into app.sync_events (event_id, account_id, device_id, entity_type, entity_id, operation, entity_version, payload)
          values (
            ${event.eventId}, ${operator.accountId}, ${device.id}, 'customer', ${event.entityId},
            ${event.operation}, ${event.entityVersion}, ${event.operation === "upsert" ? tx.json(event.payload) : null}
          ) on conflict (account_id, event_id) do nothing
        `;
      }

      const pulled = await tx`
        select sequence, event_id as "eventId", entity_id as "entityId", operation,
          entity_version as "entityVersion", payload, created_at as "createdAt"
        from app.sync_events
        where account_id = ${operator.accountId} and sequence > ${cursor}
        order by sequence asc limit 500
      `;
      const nextCursor = pulled.length ? Number(pulled[pulled.length - 1].sequence) : cursor;
      await tx`update app.devices set last_seen_at = now(), updated_at = now() where id = ${device.id}`;
      await tx`
        insert into app.device_cursors (device_id, account_id, last_sequence, updated_at)
        values (${device.id}, ${operator.accountId}, ${nextCursor}, now())
        on conflict (device_id) do update set last_sequence = greatest(app.device_cursors.last_sequence, excluded.last_sequence), updated_at = now()
      `;
      return { events: pulled, cursor: nextCursor };
    });
    return NextResponse.json(result, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ error: "Sync could not complete. Your local changes remain on this device." }, { status: 409 });
  }
}
