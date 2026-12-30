import { randomUUID } from "node:crypto";
import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";
import { validateDeviceRemovalRequest } from "@/lib/mobile-devices-contract.mjs";
import { isUuid } from "@/lib/uuid.mjs";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };

/** Returns the active operator, or a precise access failure to send to the phone. */
async function activeOperator(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return { failure: operatorAccessFailureResponse(access.reason, noStore) };
  if (access.operator.status !== "active" || access.operator.passwordChangeRequired) {
    const reason = access.operator.passwordChangeRequired ? "password_change_required" : "account_inactive";
    return { failure: operatorAccessFailureResponse(reason, noStore) };
  }
  return { operator: access.operator };
}

type DeviceRow = {
  id: string;
  displayName: string;
  appVersion: string;
  amtelSendReady: boolean;
  sahalSmsReady: boolean;
  mycashSmsReady: boolean;
  evcSmsReady: boolean;
  lastSeenAt: Date | string | null;
  createdAt: Date | string;
};

export async function GET(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const sql = requireDatabase();
  const devices = await sql<DeviceRow[]>`
    select id, display_name as "displayName", app_version as "appVersion",
      amtelsend_ready as "amtelSendReady",
      sahal_sms_ready as "sahalSmsReady",
      mycash_sms_ready as "mycashSmsReady",
      evc_sms_ready as "evcSmsReady",
      last_seen_at as "lastSeenAt", created_at as "createdAt"
    from app.devices
    where account_id = ${operator.accountId} and revoked_at is null
    order by created_at asc
  `;
  return NextResponse.json(
    { devices },
    { headers: noStore }
  );
}

export async function POST(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const body = await request.json().catch(() => null);
  const installationId = typeof body?.installationId === "string" ? body.installationId : "";
  const displayName = typeof body?.displayName === "string" ? body.displayName.trim().slice(0, 100) : "Android device";
  const appVersion = typeof body?.appVersion === "string" ? body.appVersion.slice(0, 40) : "unknown";
  if (!isUuid(installationId)) return NextResponse.json({ code: "invalid_request", error: "Invalid device identifier." }, { status: 400, headers: noStore });
  const sql = requireDatabase();
  try {
    const [device] = await sql<{ id: string }[]>`
      insert into app.devices (
        id, account_id, installation_id, display_name, app_version,
        amtelsend_ready, sahal_sms_ready, mycash_sms_ready, evc_sms_ready, last_seen_at, revoked_at
      ) values (
        ${randomUUID()}, ${operator.accountId}, ${installationId}, ${displayName}, ${appVersion},
        ${body?.amtelSendReady === true}, ${body?.sahalSmsReady === true}, ${body?.mycashSmsReady === true}, ${body?.evcSmsReady === true}, now(), null
      )
      on conflict (account_id, installation_id) do update set
        display_name = excluded.display_name, app_version = excluded.app_version,
        amtelsend_ready = excluded.amtelsend_ready,
        sahal_sms_ready = excluded.sahal_sms_ready,
        mycash_sms_ready = excluded.mycash_sms_ready,
        evc_sms_ready = excluded.evc_sms_ready,
        last_seen_at = now(), updated_at = now()
      where app.devices.revoked_at is null
      returning id
    `;
    if (!device) {
      // A removed device must not clear its own revocation by registering again.
      return NextResponse.json(
        { code: "device_revoked", error: "This phone was removed from the account. An administrator must authorize it again." },
        { status: 409, headers: noStore }
      );
    }
    return NextResponse.json({ deviceId: device.id }, { headers: noStore });
  } catch {
    return NextResponse.json({ code: "device_registration_unavailable", error: "Device registration is temporarily unavailable." }, { status: 503, headers: noStore });
  }
}

export async function DELETE(request: NextRequest) {
  const access = await activeOperator(request);
  if (access.failure) {
    return NextResponse.json(access.failure.body, { status: access.failure.status, headers: access.failure.headers });
  }
  const operator = access.operator;
  const validation = validateDeviceRemovalRequest(await request.json().catch(() => null));
  if (!validation.ok || !validation.data) {
    return NextResponse.json(
      { code: "invalid_request", error: validation.error ?? "Invalid device removal request." },
      { status: 400, headers: noStore }
    );
  }
  const { currentDeviceId, deviceId } = validation.data;
  const sql = requireDatabase();

  const [currentDevice] = await sql<{ id: string }[]>`
    select id from app.devices
    where id = ${currentDeviceId} and account_id = ${operator.accountId} and revoked_at is null
    limit 1
  `;
  if (!currentDevice) {
    return NextResponse.json(
      { code: "device_unavailable", error: "This phone is not registered or has been revoked. Sign in again to register it." },
      { status: 409, headers: noStore }
    );
  }

  const [revoked] = await sql<{ id: string }[]>`
    update app.devices
    set revoked_at = now(), updated_at = now()
    where id = ${deviceId}
      and account_id = ${operator.accountId}
      and id <> ${currentDeviceId}
      and revoked_at is null
    returning id
  `;
  if (!revoked) {
    // Either the device is not this account's, or it was already removed. Never
    // reveal another account's device; repeated removal is idempotent.
    const [existing] = await sql<{ id: string }[]>`
      select id from app.devices
      where id = ${deviceId} and account_id = ${operator.accountId}
      limit 1
    `;
    if (!existing) {
      return NextResponse.json({ code: "device_not_found", error: "Device not found for this account." }, { status: 404, headers: noStore });
    }
  }
  return NextResponse.json({ revoked: true }, { headers: noStore });
}
