import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";
import {
  validateCreateRequest,
  validateListQuery,
  validateSettleRequest,
} from "@/lib/mobile-recharge-contract.mjs";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };
const requestTtlMinutes = 10;

const requestColumns = `
  id, transaction_sync_id as "transactionSyncId",
  requested_by_device_id as "requestedByDeviceId",
  target_device_id as "targetDeviceId",
  expected_updated_at as "expectedUpdatedAt",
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

async function activeOperator(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return { failure: operatorAccessFailureResponse(access.reason, noStore) };
  if (access.operator.status !== "active" || access.operator.passwordChangeRequired) {
    const reason = access.operator.passwordChangeRequired ? "password_change_required" : "account_inactive";
    return { failure: operatorAccessFailureResponse(reason, noStore) };
  }
  return { operator: access.operator };
}

/**
 * Creates, lists, and settles phone-to-phone recharge requests.
 *
 * Executable recharge never happens here: the target phone claims a request,
 * re-validates the transaction locally, and runs USSD through its existing queue.
 */
export async function POST(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const body = await request.json().catch(() => null);
  const validation = validateCreateRequest(body);
  if (!validation.ok || !validation.data) {
    return NextResponse.json({ error: validation.error }, { status: 400, headers: noStore });
  }
  const { deviceId, targetDeviceId, transactionSyncId, idempotencyKey, expectedUpdatedAt } = validation.data;

  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();
  if (!(await activeDevice(sql, operator.accountId, targetDeviceId))) return deviceUnavailable();

  try {
    // An expired request that nobody polled still holds the one-open-request index.
    await sql`
      update app.recharge_requests
      set status = 'EXPIRED', updated_at = now()
      where account_id = ${operator.accountId}
        and status in ('PENDING', 'CLAIMED')
        and expires_at < now()
    `;
    const [created] = await sql<{ id: string }[]>`
      insert into app.recharge_requests (
        account_id, requested_by_device_id, target_device_id,
        transaction_sync_id, expected_updated_at, idempotency_key, expires_at
      ) values (
        ${operator.accountId}, ${deviceId}, ${targetDeviceId},
        ${transactionSyncId}, ${expectedUpdatedAt}, ${idempotencyKey},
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

/**
 * Lists requests for a phone. With `requestId`, returns that request to either the source
 * or the target phone. Otherwise returns the target phone's pending and claimed work so a
 * claim left behind by a process death can be settled instead of staying stuck.
 */
export async function GET(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const query = validateListQuery(request.nextUrl.searchParams);
  if (!query.ok || !query.data) {
    return NextResponse.json({ error: query.error }, { status: 400, headers: noStore });
  }
  const { deviceId, requestId } = query.data;
  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();

  if (requestId !== null) {
    const requests = await sql`
      select ${sql.unsafe(requestColumns)}
      from app.recharge_requests
      where id = ${requestId}
        and account_id = ${operator.accountId}
        and (target_device_id = ${deviceId} or requested_by_device_id = ${deviceId})
    `;
    return NextResponse.json({ requests }, { headers: noStore });
  }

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
    where account_id = ${operator.accountId}
      and target_device_id = ${deviceId}
      and status in ('PENDING', 'CLAIMED')
    order by created_at asc
    limit 20
  `;
  return NextResponse.json({ requests }, { headers: noStore });
}

/** Claims, settles, or cancels a request. Only the owning phone may change it. */
export async function PUT(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const body = await request.json().catch(() => null);
  const validation = validateSettleRequest(body);
  if (!validation.ok || !validation.data) {
    return NextResponse.json({ error: validation.error }, { status: 400, headers: noStore });
  }
  const { deviceId, requestId, action, message } = validation.data;

  const sql = requireDatabase();
  if (!(await activeDevice(sql, operator.accountId, deviceId))) return deviceUnavailable();

  if (action === "cancel") {
    const [cancelled] = await sql`
      update app.recharge_requests
      set status = 'CANCELLED', completed_at = now(), updated_at = now()
      where id = ${requestId}
        and account_id = ${operator.accountId}
        and requested_by_device_id = ${deviceId}
        and status = 'PENDING'
      returning ${sql.unsafe(requestColumns)}
    `;
    if (!cancelled) {
      return NextResponse.json(
        { error: "This request cannot be cancelled anymore." },
        { status: 409, headers: noStore }
      );
    }
    return NextResponse.json({ request: cancelled }, { headers: noStore });
  }

  if (action === "claim") {
    const [claimed] = await sql`
      update app.recharge_requests
      set status = 'CLAIMED', claimed_at = now(), updated_at = now(),
        expires_at = now() + (${requestTtlMinutes}::text || ' minutes')::interval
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
