import { NextResponse } from "next/server";
import { requireDatabase } from "@/lib/database";

export const runtime = "nodejs";

export async function GET() {
  try {
    const sql = requireDatabase();
    await sql`select 1`;
    return NextResponse.json({ status: "ok" }, { headers: { "Cache-Control": "no-store" } });
  } catch {
    return NextResponse.json({ status: "unavailable" }, { status: 503, headers: { "Cache-Control": "no-store" } });
  }
}
