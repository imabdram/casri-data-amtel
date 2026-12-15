import postgres from "postgres";

const { DATABASE_URL, BOOTSTRAP_ADMIN_ID, BOOTSTRAP_ADMIN_EMAIL, BOOTSTRAP_ADMIN_USERNAME } = process.env;
if (![DATABASE_URL, BOOTSTRAP_ADMIN_ID, BOOTSTRAP_ADMIN_EMAIL, BOOTSTRAP_ADMIN_USERNAME].every(Boolean)) {
  throw new Error("Missing bootstrap environment values.");
}

const sql = postgres(DATABASE_URL, { max: 1, connect_timeout: 15 });
try {
  const [existing] = await sql`select count(*)::int as count from app.admin_users`;
  if (existing.count > 0) throw new Error("An administrator is already provisioned.");
  const [duplicate] = await sql`
    select exists (
      select 1 from app.account_members where email = ${BOOTSTRAP_ADMIN_EMAIL} or username = ${BOOTSTRAP_ADMIN_USERNAME}
      union all
      select 1 from app.admin_users where email = ${BOOTSTRAP_ADMIN_EMAIL} or username = ${BOOTSTRAP_ADMIN_USERNAME}
    ) as exists
  `;
  if (duplicate.exists) throw new Error("The email or username is already assigned.");

  await sql.begin(async (tx) => {
    await tx`
      insert into app.admin_users (auth_user_id, email, username, password_change_required)
      values (${BOOTSTRAP_ADMIN_ID}, ${BOOTSTRAP_ADMIN_EMAIL}, ${BOOTSTRAP_ADMIN_USERNAME}, true)
    `;
  });
  process.stdout.write("Administrator mapping created. The initial password must be changed at first sign-in.\n");
} finally {
  await sql.end({ timeout: 5 });
}
