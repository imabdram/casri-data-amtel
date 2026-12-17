import { randomUUID } from "node:crypto";
import { NextRequest, NextResponse } from "next/server";
import { requireOperator } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import {
  deviceLimitState,
  validateDeviceRemovalRequest,
} from "@/lib/mobile-devices-contract.mjs";

export const runtime = "nodejs";

const noStore = { "Cache-Control": "no-store" };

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
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") {
    return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401, headers: noStore });
  }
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
  const limit = deviceLimitState(devices.length);
  return NextResponse.json(
    {
      devices,
      limit: limit.limit,
      canRegister: limit.canRegister,
    },
    { headers: noStore }
  );
}

export async function POST(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401 });
  const body = await request.json().catch(() => null);
  const installationId = typeof body?.installationId === "string" ? body.installationId : "";
  const displayName = typeof body?.displayName === "string" ? body.displayName.trim().slice(0, 100) : "Android device";
  const appVersion = typeof body?.appVersion === "string" ? body.appVersion.slice(0, 40) : "unknown";
  if (!/^[0-9a-f-]{36}$/i.test(installationId)) return NextResponse.json({ error: "Invalid device identifier." }, { status: 400 });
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
        last_seen_at = now(), updated_at = now(), revoked_at = null
      returning id
    `;
    await sql`
      insert into app.device_cursors (device_id, account_id, last_sequence)
      values (${device.id}, ${operator.accountId}, 0)
      on conflict (device_id) do nothing
    `;
    return NextResponse.json({ deviceId: device.id }, { headers: noStore });
  } catch (failure) {
    const code = typeof failure === "object" && failure !== null && "code" in failure
      ? String((failure as { code?: unknown }).code)
      : "";
    if (code === "23514") {
      return NextResponse.json(
        { error: "This account already has two active devices. Remove an existing device to continue.", code: "device_limit_reached" },
        { status: 409, headers: noStore }
      );
    }
    return NextResponse.json({ error: "Device registration is temporarily unavailable." }, { status: 503, headers: noStore });
  }
}

export async function DELETE(request: NextRequest) {
  const operator = await requireOperator(request);
  if (!operator || operator.status !== "active") {
    return NextResponse.json({ error: "Sign in to an active operator account." }, { status: 401, headers: noStore });
  }
  const validation = validateDeviceRemovalRequest(await request.json().catch(() => null));
  if (!validation.ok || !validation.data) {
    return NextResponse.json(
      { error: validation.error ?? "Invalid device removal request." },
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
      return NextResponse.json({ error: "Device not found for this account." }, { status: 404, headers: noStore });
    }
  }
  return NextResponse.json({ revoked: true }, { headers: noStore });
}
