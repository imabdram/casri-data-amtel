import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { operatorAccessFailureResponse } from "@/lib/operator-access-errors.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

export async function POST(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) {
    const failure = operatorAccessFailureResponse(access.reason, noStore);
    return NextResponse.json(failure.body, { status: failure.status, headers: failure.headers });
  }
  const body = await request.json().catch(() => null);
  const deviceId = typeof body?.deviceId === "string" ? body.deviceId : "";
  const commandId = typeof body?.commandId === "string" ? body.commandId : "";
  const status = body?.status === "DONE" || body?.status === "FAILED" || body?.status === "EXPIRED" ? body.status : "";
  const result = body?.result && typeof body.result === "object" && !Array.isArray(body.result) ? body.result : null;
  const errorMessage = typeof body?.errorMessage === "string" ? body.errorMessage.slice(0, 500) : null;
  if (!deviceId || !commandId || !status) return NextResponse.json({ error: "Invalid ack." }, { status: 400, headers: noStore });

  const sql = requireDatabase();
  const [device] = await sql<{ id: string }[]>`
    select id from app.devices where id = ${deviceId}::uuid and account_id = ${access.operator.accountId} and revoked_at is null limit 1
  `;
  if (!device) return NextResponse.json({ code: "device_unavailable", error: "Device not registered or revoked." }, { status: 409, headers: noStore });

  const [row] = await sql<any[]>`
    update app.device_commands
    set status = ${status}, completed_at = now(), updated_at = now(), result = ${result ? JSON.stringify(result) : null}::jsonb, error_message = ${errorMessage}
    where id = ${commandId}::uuid and account_id = ${access.operator.accountId} and device_id = ${deviceId}::uuid and status in ('PENDING','CLAIMED')
    returning id::text, status
  `;
  if (!row) return NextResponse.json({ ok: true, ignored: true }, { headers: noStore });
  return NextResponse.json({ ok: true, command: row }, { headers: noStore });
}
