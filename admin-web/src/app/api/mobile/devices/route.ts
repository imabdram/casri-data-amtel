import { randomUUID } from "node:crypto";
import { NextRequest, NextResponse } from "next/server";
import { requireOperator } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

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
    return NextResponse.json({ deviceId: device.id }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ error: "This operator already has two active devices. Remove an existing device to continue." }, { status: 409 });
  }
}
