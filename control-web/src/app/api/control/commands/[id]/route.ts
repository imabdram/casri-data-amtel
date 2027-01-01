import { NextRequest, NextResponse } from "next/server";
import { resolveOperatorAccess } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { isSameOrigin } from "@/lib/request-guards.mjs";

export const runtime = "nodejs";
const noStore = { "Cache-Control": "no-store" };

export async function DELETE(request: NextRequest, ctx: { params: Promise<{ id: string }> }) {
  if (!isSameOrigin(request.headers.get("origin"), request.nextUrl.origin)) return NextResponse.json({ error: "Request rejected." }, { status: 403, headers: noStore });
  const access = await resolveOperatorAccess(request);
  if (!access.ok) return NextResponse.json({ error: "Unauthorized." }, { status: 401, headers: noStore });
  const { id } = await ctx.params;
  const sql = requireDatabase();
  const [row] = await sql<any[]>`
    update app.device_commands
    set status = 'CANCELLED', completed_at = now(), updated_at = now(), error_message = coalesce(error_message, 'Cancelled from website')
    where id = ${id}::uuid and account_id = ${access.operator.accountId} and status in ('PENDING','CLAIMED')
    returning id::text, status
  `;
  if (!row) return NextResponse.json({ error: "Command not found or cannot be cancelled." }, { status: 404, headers: noStore });
  return NextResponse.json({ ok: true, command: row }, { headers: noStore });
}
