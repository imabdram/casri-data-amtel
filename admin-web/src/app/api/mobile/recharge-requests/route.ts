import { NextRequest, NextResponse } from "next/server";
import { requireOperator } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const idempotencyPattern = /^[A-Za-z0-9_-]{8,100}$/;
const requestTtlMinutes = 10;

const requestColumns = `
  id, transaction_sync_id as "transactionSyncId",
  requested_by_device_id as "requestedByDeviceId",
  target_device_id as "targetDeviceId",
  status, message, expires_at as "expiresAt",
  claimed_at as "claimedAt", completed_at as "completedAt",
  created_at as "createdAt"
`;

type DeviceRow = { id: string };

function deviceUnavailable() {
  return NextResponse.json(
    {
      code: "device_unavailable",
      error: "This phone is not registered or has been revoked. Sign in again to register it.",
    },
    { status: 409, headers: noStore }
  );
}

async function activeDevice(sql: ReturnType<typeof requireDatabase>, accountId: string, deviceId: string) {
  const [device] = await sql<DeviceRow[]>`
    select id from app.devices
    where id = ${deviceId} and account_id = ${accountId} and revoked_at is null
  `;
  return device ?? null;
}

/**
 * Creates, lists, and settles phone-to-phone recharge requests.
 *
 * Executable recharge never happens here: the target phone claims a request,
 * re-validates the transaction locally, and runs USSD through its existing queue.
 */
export async function POST(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") {
    return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401, headers: noStore });
  }
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const targetDeviceId = typeof body?.targetDeviceId === "string" ? body.targetDeviceId : "";
  const transactionSyncId = typeof body?.transactionSyncId === "string" ? body.transactionSyncId : "";
  const idempotencyKey = typeof body?.idempotencyKey === "string" ? body.idempotencyKey : "";
  if (!uuidPattern.test(deviceId) || !uuidPattern.test(targetDeviceId) || !uuidPattern.test(transactionSyncId)) {
    return NextResponse.json({ error: "Invalid recharge request." }, { status: 400, headers: noStore });
  }
  if (deviceId === targetDeviceId) {
    return NextResponse.json({ error: "Choose another phone." }, { status: 400, headers: noStore });
  }
  if (!idempotencyPattern.test(idempotencyKey)) {
    return NextResponse.json({ error: "Invalid request key." }, { status: 400, headers: noStore });
  }

  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();
  if (!(await activeDevice(sql, operator.accountId, targetDeviceId))) return deviceUnavailable();

  try {
    const [created] = await sql<{ id: string }[]>`
      insert into app.recharge_requests (
        account_id, requested_by_device_id, target_device_id,
        transaction_sync_id, idempotency_key, expires_at
      ) values (
        ${operator.accountId}, ${deviceId}, ${targetDeviceId},
        ${transactionSyncId}, ${idempotencyKey},
        now() + (${requestTtlMinutes}::text || ' minutes')::interval
      )
      on conflict (account_id, idempotency_key) do nothing
      returning id
    `;
    if (!created) {
      const [existing] = await sql<{ id: string }[]>`
        select id from app.recharge_requests
        where account_id = ${operator.accountId} and idempotency_key = ${idempotencyKey}
      `;
      return NextResponse.json({ requestId: existing?.id ?? null }, { headers: noStore });
    }
    return NextResponse.json({ requestId: created.id }, { status: 201, headers: noStore });
  } catch (failure) {
    const code = (failure as { code?: string } | null)?.code;
    if (code === "23505") {
      return NextResponse.json(
        { error: "Another recharge request for this transaction is already open." },
        { status: 409, headers: noStore }
      );
    }
    return NextResponse.json(
      { error: "Recharge requests are temporarily unavailable." },
      { status: 503, headers: noStore }
    );
  }
}

/** Returns this target phone's pending requests. */
export async function GET(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") {
    return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401, headers: noStore });
  }
  const deviceId = request.nextUrl.searchParams.get("deviceId") ?? "";
  if (!uuidPattern.test(deviceId)) {
    return NextResponse.json({ error: "Invalid device." }, { status: 400, headers: noStore });
  }
  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();

  await sql`
    update app.recharge_requests
    set status = 'EXPIRED', updated_at = now()
    where account_id = ${operator.accountId}
      and target_device_id = ${deviceId}
      and status = 'PENDING' and expires_at < now()
  `;
  const requests = await sql`
    select ${sql.unsafe(requestColumns)}
    from app.recharge_requests
    where account_id = ${operator.accountId} and target_device_id = ${deviceId} and status = 'PENDING'
    order by created_at asc
    limit 20
  `;
  return NextResponse.json({ requests }, { headers: noStore });
}

/** Claims a request or reports its outcome from the target phone. */
export async function PUT(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") {
    return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401, headers: noStore });
  }
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const requestId = typeof body?.requestId === "string" ? body.requestId : "";
  const action = typeof body?.action === "string" ? body.action : "";
  const message = typeof body?.message === "string" ? body.message.slice(0, 500) : null;
  if (!uuidPattern.test(deviceId) || !uuidPattern.test(requestId)) {
    return NextResponse.json({ error: "Invalid recharge request." }, { status: 400, headers: noStore });
  }
  if (!["claim", "accepted", "rejected"].includes(action)) {
    return NextResponse.json({ error: "Invalid action." }, { status: 400, headers: noStore });
  }

  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();

  if (action === "claim") {
    const [claimed] = await sql`
      update app.recharge_requests
      set status = 'CLAIMED', claimed_at = now(), updated_at = now()
      where id = ${requestId}
        and account_id = ${operator.accountId}
        and target_device_id = ${deviceId}
        and status = 'PENDING'
        and expires_at > now()
      returning ${sql.unsafe(requestColumns)}
    `;
    if (!claimed) {
      return NextResponse.json(
        { error: "This request was already handled, expired, or belongs to another phone." },
        { status: 409, headers: noStore }
      );
    }
    return NextResponse.json({ request: claimed }, { headers: noStore });
  }

  const nextStatus = action === "accepted" ? "ACCEPTED" : "REJECTED";
  const [settled] = await sql`
    update app.recharge_requests
    set status = ${nextStatus}, message = ${message}, completed_at = now(), updated_at = now()
    where id = ${requestId}
      and account_id = ${operator.accountId}
      and target_device_id = ${deviceId}
      and status = 'CLAIMED'
    returning ${sql.unsafe(requestColumns)}
  `;
  if (!settled) {
    return NextResponse.json({ error: "This request is not claimed by this phone." }, { status: 409, headers: noStore });
  }
  return NextResponse.json({ request: settled }, { headers: noStore });
}
