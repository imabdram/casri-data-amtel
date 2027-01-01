import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { isSameOrigin } from "@/lib/request-guards.mjs";
import { ALLOWED_SETTINGS } from "@/lib/control-commands.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

export async function GET(request: NextRequest) {
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const sql = requireDatabase();
  const rows = await sql<{ key: string; value: unknown; updated_at: string }[]>`
    select key, value, updated_at::text from app.account_settings where account_id = ${access.operator.accountId}
  `;
  const settings: Record<string, unknown> = {};
  for (const r of rows) settings[r.key] = r.value;
  return NextResponse.json({ settings }, { headers: noStore });
}

export async function POST(request: NextRequest) {
  if (!isSameOrigin(request.headers.get("origin"), request.nextUrl.origin)) return NextResponse.json({ error: "Request rejected." }, { status: 403, headers: noStore });
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const body = await request.json().catch(() => null);
  const key = typeof body?.key === "string" ? body.key : "";
  if (!ALLOWED_SETTINGS.has(key)) return NextResponse.json({ error: "Setting not allowed." }, { status: 400, headers: noStore });
  if (typeof body?.value !== "boolean") return NextResponse.json({ error: "Boolean value required." }, { status: 400, headers: noStore });
  const sql = requireDatabase();
  await sql`
    insert into app.account_settings (account_id, key, value, updated_by, updated_at)
    values (${access.operator.accountId}, ${key}, ${JSON.stringify(body.value)}::jsonb, ${access.operator.id}, now())
    on conflict (account_id, key) do update set value = excluded.value, updated_by = excluded.updated_by, updated_at = now()
  `;
  return NextResponse.json({ ok: true }, { headers: noStore });
}
