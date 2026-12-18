import { NextRequest, NextResponse } from "next/server";
import {
  MobileSyncDeviceError,
  processCustomerSync,
  validateSyncRequest,
} from "@/lib/mobile-sync-contract.mjs";
import type {
  CustomerSyncEvent,
  SyncStore,
  SyncTransaction,
} from "@/lib/mobile-sync-contract.mjs";
import { resolveOperatorAccess } from "@/lib/auth";
import type { OperatorAccessFailure } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };

const accessErrors: Record<OperatorAccessFailure, { status: number; error: string }> = {
  authentication_required: { status: 401, error: "Your sign-in expired. Sign in again." },
  account_access_denied: { status: 403, error: "This account is not available for this operator." },
  account_suspended: { status: 403, error: "This account is suspended. Contact an administrator." },
  account_inactive: { status: 403, error: "This account is not active yet." },
  password_change_required: { status: 403, error: "Change your password before syncing." },
};

export async function POST(request: NextRequest) {
  try {
    const access = await resolveOperatorAccess(request);
    if (!access.ok) {
      const failure = accessErrors[access.reason];
      return NextResponse.json(
        { code: access.reason, error: failure.error },
        { status: failure.status, headers: noStore }
      );
    }
    if (access.operator.status !== "active") {
      return NextResponse.json(
        { code: "account_inactive", error: accessErrors.account_inactive.error },
        { status: 403, headers: noStore }
      );
    }
    const operator = access.operator;

    const body: unknown = await request.json().catch(() => null);
    const validation = validateSyncRequest(body);
    if (!validation.ok) {
      return NextResponse.json(
        { code: validation.code ?? "invalid_request", error: validation.error },
        { status: 400, headers: noStore }
      );
    }

    const sql = requireDatabase();
    const store: SyncStore = {
      transaction: (work) => sql.begin(async (tx) => {
        const transaction: SyncTransaction = {
          findActiveDevice: async (accountId, deviceId) => {
            const [device] = await tx<{ id: string }[]>`
              select id from app.devices
              where id = ${deviceId} and account_id = ${accountId} and revoked_at is null
              for update
            `;
            return device ?? null;
          },
          insertEventIfAbsent: async (accountId, deviceId, event: CustomerSyncEvent) => {
            await tx`
              insert into app.sync_events
                (event_id, account_id, device_id, entity_type, entity_id, operation, entity_version, payload)
              values (
                ${event.eventId}, ${accountId}, ${deviceId}, ${event.entityType}, ${event.entityId},
                ${event.operation}, ${event.entityVersion},
                ${event.operation === "upsert" ? tx.json(event.payload ?? {}) : null}
              )
              on conflict (account_id, event_id) do nothing
            `;
          },
          listEventsAfter: async (accountId, cursor, limit) => tx`
            select sequence, event_id as "eventId", entity_id as "entityId", entity_type as "entityType",
              operation, entity_version as "entityVersion", payload, created_at as "createdAt",
              device_id as "deviceId"
            from app.sync_events
            where account_id = ${accountId} and sequence > ${cursor}
            order by sequence asc limit ${limit}
          `,
          touchDevice: async (deviceId, accountId, cursor) => {
            await tx`
              update app.devices set last_seen_at = now(), updated_at = now()
              where id = ${deviceId} and account_id = ${accountId}
            `;
            await tx`
              insert into app.device_cursors (device_id, account_id, last_sequence, updated_at)
              values (${deviceId}, ${accountId}, ${cursor}, now())
              on conflict (device_id) do update
              set last_sequence = greatest(app.device_cursors.last_sequence, excluded.last_sequence),
                  updated_at = now()
            `;
          },
        };
        return work(transaction);
      }),
    };

    try {
      const result = await processCustomerSync(operator.accountId, validation.data, store);
      return NextResponse.json(result, { headers: noStore });
    } catch (failure) {
      if (failure instanceof MobileSyncDeviceError) {
        return NextResponse.json(
          { code: "device_unavailable", error: "This phone is not registered or has been revoked. Sign in again to register it." },
          { status: 409, headers: noStore }
        );
      }
      return NextResponse.json(
        { code: "sync_unavailable", error: "Sync could not complete. Local changes remain on this phone." },
        { status: 503, headers: noStore }
      );
    }
  } catch {
    // Database or unexpected infrastructure failure: retryable, never a permanent state.
    return NextResponse.json(
      { code: "sync_unavailable", error: "Sync is temporarily unavailable. Local changes remain on this phone." },
      { status: 503, headers: noStore }
    );
  }
}
