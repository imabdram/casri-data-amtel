import { NextRequest, NextResponse } from "next/server";
import {
  currentAuthCookies,
  isSameOriginRequest,
  NeonAuthTimeoutError,
  neonAuthRequest,
  requireAdmin,
} from "@/lib/auth";
import { requireDatabase } from "@/lib/database";
import { managedAuthCreateDuplicate } from "@/lib/managed-auth-create.mjs";

export const runtime = "nodejs";
export const maxDuration = 30;

export async function GET(request: NextRequest) {
  if (!(await requireAdmin(request))) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const sql = requireDatabase();
  const operators = await sql`
    select m.auth_user_id as id, m.username::text, m.email::text, m.status,
      m.password_change_required as "passwordChangeRequired",
      m.created_at as "createdAt", a.id as "accountId",
      count(d.id) filter (where d.revoked_at is null)::int as "activeDevices"
    from app.account_members m
    join app.accounts a on a.id = m.account_id
    left join app.devices d on d.account_id = a.id
    group by m.auth_user_id, m.username, m.email, m.status, m.created_at, a.id
    order by m.created_at desc
  `;
  return NextResponse.json({ operators }, { headers: { "Cache-Control": "no-store" } });
}

export async function POST(request: NextRequest) {
  if (!isSameOriginRequest(request)) return NextResponse.json({ error: "Request rejected." }, { status: 403 });
  const admin = await requireAdmin(request);
  if (!admin) return NextResponse.json({ error: "Unauthorized." }, { status: 401 });
  const body = await request.json().catch(() => null);
  const username = typeof body?.username === "string" ? body.username.trim() : "";
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  const name = typeof body?.name === "string" ? body.name.trim() : "";
  const initialPassword = typeof body?.initialPassword === "string" ? body.initialPassword : "";
  if (!/^[a-zA-Z0-9._-]{3,32}$/.test(username) || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || name.length > 100 || initialPassword.length < 10 || initialPassword.length > 128) {
    return NextResponse.json({ error: "Enter a valid username, email, and initial password of at least 10 characters." }, { status: 400 });
  }

  const sql = requireDatabase();
  const [collision] = await sql<{ exists: boolean }[]>`
    select exists(
      select 1 from app.account_members where username = ${username} or email = ${email}
      union all
      select 1 from app.admin_users where username = ${username} or email = ${email}
    ) as exists
  `;
  if (collision.exists) return NextResponse.json({ error: "That username or email is already in use." }, { status: 409 });

  const cookies = currentAuthCookies(request);
  let authUserId: string | undefined;
  try {
    const createManagedUser = () => neonAuthRequest("admin/create-user", {
      method: "POST",
      cookies,
      headers: { Origin: request.nextUrl.origin },
      // Omit `role` so Better Auth uses its default "user" role without requiring the
      // admin to also hold the separate "set-role" permission.
      body: { email, name: name || username, password: initialPassword },
    });
    let created = await createManagedUser();
    let result = await created.json().catch(() => null);
    if (!created.ok && managedAuthCreateDuplicate(created, result)) {
      // A previous creation may have committed in Better Auth but failed before the app
      // account/member row was saved (or timed out). No app row matches this username/email,
      // so remove that invisible orphan and retry once.
      if (await removeOrphanAuthUser(email, cookies, request.nextUrl.origin, sql)) {
        created = await createManagedUser();
        result = await created.json().catch(() => null);
      }
    }
    if (!created.ok) {
      console.error(`[admin/operators] managed-auth create-user rejected request with status ${created.status}`);
      if (managedAuthCreateDuplicate(created, result)) {
        return NextResponse.json({ error: "That username or email is already in use." }, { status: 409 });
      }
      if (created.status === 401 || created.status === 403) {
        return NextResponse.json(
          { error: "Your admin session could not create the operator. Confirm this site's origin is trusted by Neon Auth and the admin role is enabled, then sign in again." },
          { status: 502 },
        );
      }
      if (created.status === 404) {
        return NextResponse.json(
          { error: "The managed authentication admin endpoint is unavailable. Confirm the admin user API is enabled for this environment." },
          { status: 502 },
        );
      }
      return NextResponse.json({ error: "The account could not be created. Check the managed-auth admin configuration." }, { status: 502 });
    }
    const createdUserId = result?.user?.id ?? result?.id;
    if (typeof createdUserId !== "string") {
      console.error("[admin/operators] managed-auth create-user returned no user id");
      await removeOrphanAuthUser(email, cookies, request.nextUrl.origin, sql);
      return NextResponse.json({ error: "The account could not be created. Check the managed-auth admin configuration." }, { status: 502 });
    }
    authUserId = createdUserId;

    await sql.begin(async (transaction) => {
      const [account] = await transaction<{ id: string }[]>`insert into app.accounts default values returning id`;
      if (!account?.id) throw new Error("Account insert returned no id");
      await transaction`
        insert into app.account_members (auth_user_id, account_id, email, username, status, password_change_required)
        values (${createdUserId}, ${account.id}, ${email}, ${username}, 'invited', true)
      `;
    });
    return NextResponse.json({ ok: true, message: "Operator created. They must change the initial password at first sign-in." }, { status: 201 });
  } catch (error) {
    if (authUserId) {
      try {
        const cleanup = await neonAuthRequest("admin/remove-user", {
          method: "POST",
          cookies,
          headers: { Origin: request.nextUrl.origin },
          body: { userId: authUserId },
        });
        if (!cleanup.ok) {
          console.error(`[admin/operators] cleanup remove-user failed with status ${cleanup.status}`);
        }
      } catch (cleanupError) {
        console.error(
          `[admin/operators] cleanup remove-user failed: ${cleanupError instanceof Error ? cleanupError.name : "UnknownError"}`,
        );
      }
    }
    if (error instanceof NeonAuthTimeoutError) {
      console.error("[admin/operators] managed-auth request timed out");
      return NextResponse.json(
        { error: "The managed authentication service did not respond in time. Check the operator list before retrying." },
        { status: 504 },
      );
    }
    const code = (error as { code?: unknown } | null)?.code;
    if (code === "23505") {
      return NextResponse.json({ error: "That username or email is already in use." }, { status: 409 });
    }
    console.error(`[admin/operators] operator provisioning failed: ${error instanceof Error ? error.name : "UnknownError"}`);
    return NextResponse.json({ error: "Account creation failed. Check the managed-auth configuration and try again." }, { status: 503 });
  }
}

/**
 * Removes a Better Auth user with no matching app admin/operator record. Such an orphan
 * is created when `admin/create-user` succeeds but the app transaction fails or times out;
 * it blocks retries with a duplicate-email error and never appears in the operator list.
 */
async function removeOrphanAuthUser(
  email: string,
  cookies: ReturnType<typeof currentAuthCookies>,
  origin: string,
  sql: ReturnType<typeof requireDatabase>,
) {
  try {
    const query = `admin/list-users?searchField=email&searchOperator=eq&searchValue=${encodeURIComponent(email)}`;
    const listed = await neonAuthRequest(query, { cookies, headers: { Origin: origin } });
    if (!listed.ok) return false;
    const body = await listed.json().catch(() => null);
    const users = Array.isArray(body?.users) ? body.users : [];
    for (const user of users) {
      const id = user?.id;
      if (typeof id !== "string" || String(user?.email ?? "").toLowerCase() !== email) continue;
      const [linked] = await sql<{ exists: boolean }[]>`
        select exists(
          select 1 from app.account_members where auth_user_id = ${id} or email = ${email}
          union all
          select 1 from app.admin_users where auth_user_id = ${id} or email = ${email}
        ) as exists
      `;
      if (linked.exists) continue;
      const removed = await neonAuthRequest("admin/remove-user", {
        method: "POST",
        cookies,
        headers: { Origin: origin },
        body: { userId: id },
      });
      return removed.ok;
    }
  } catch (error) {
    console.error(`[admin/operators] orphan cleanup failed: ${error instanceof Error ? error.name : "UnknownError"}`);
  }
  return false;
}
