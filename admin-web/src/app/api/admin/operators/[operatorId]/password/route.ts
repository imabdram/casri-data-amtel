import { NextRequest, NextResponse } from "next/server";
import { currentAuthCookies, isSameOriginRequest, neonAuthRequest, requireAdmin } from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { resetOperatorPassword } from "@/lib/operator-password-reset.mjs";

export const runtime = "nodejs";
export const maxDuration = 30;

type RouteContext = { params: Promise<{ operatorId: string }> };

export async function POST(request: NextRequest, context: RouteContext) {
  const { operatorId } = await context.params;
  const body = await request.json().catch(() => null);
  const initialPassword = typeof body?.initialPassword === "string" ? body.initialPassword : "";
  const confirmInitialPassword =
    typeof body?.confirmInitialPassword === "string" ? body.confirmInitialPassword : "";
  const cookies = currentAuthCookies(request);
  const sql = requireDatabase();

  const result = await resetOperatorPassword({
    sameOrigin: isSameOriginRequest(request),
    requireAdmin: () => requireAdmin(request),
    operatorId,
    initialPassword,
    confirmPassword: confirmInitialPassword,
    findOperator: async (id: string) => {
      const [operator] = await sql<{ authUserId: string; passwordChangeRequired: boolean }[]>`
        select m.auth_user_id as "authUserId",
          m.password_change_required as "passwordChangeRequired"
        from app.account_members m
        where m.auth_user_id = ${id}
          and not exists (
            select 1 from app.admin_users a where a.auth_user_id = ${id}
          )
        limit 1
      `;
      return operator ?? null;
    },
    setPasswordChangeRequired: async (id: string, required: boolean) => {
      await sql`
        update app.account_members
        set password_change_required = ${required}, updated_at = now()
        where auth_user_id = ${id}
      `;
    },
    setAuthPassword: async (userId: string, newPassword: string) =>
      neonAuthRequest("admin/set-user-password", {
        method: "POST",
        cookies,
        headers: { Origin: request.nextUrl.origin },
        body: { userId, newPassword },
      }),
    revokeSessions: async (userId: string) =>
      neonAuthRequest("admin/revoke-user-sessions", {
        method: "POST",
        cookies,
        headers: { Origin: request.nextUrl.origin },
        body: { userId },
      }),
    logger: (message = "") => console.error(`[admin/operators/password] ${message}`),
  });

  return NextResponse.json(result.body, {
    status: result.status,
    headers: { "Cache-Control": "no-store" },
  });
}
