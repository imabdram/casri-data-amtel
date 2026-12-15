import { NextRequest, NextResponse } from "next/server";
import { clearAuthCookie, currentAuthCookies, isSameOriginRequest, neonAuthRequest } from "@/lib/auth";

export const runtime = "nodejs";

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const cookies = currentAuthCookies(request);
  if (Object.keys(cookies).length) await neonAuthRequest("sign-out", { method: "POST", cookies, headers: { Origin: request.nextUrl.origin } }).catch(() => undefined);
  return clearAuthCookie(NextResponse.json({ ok: true }, { headers: { "Cache-Control": "no-store" } }));
}
