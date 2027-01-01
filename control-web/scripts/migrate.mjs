import { readdir, readFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import postgres from "postgres";

const databaseUrl = process.env.DATABASE_URL;
if (!databaseUrl) {
  throw new Error("DATABASE_URL is required. Keep it in your shell environment; never commit it.");
}

const migrationsPath = fileURLToPath(new URL("../../database/migrations/", import.meta.url));
const sql = postgres(databaseUrl, { max: 1, connect_timeout: 15, idle_timeout: 5 });
// One migrator at a time: two deploys must not apply the same file twice.
const migrationLockId = 727274001;

try {
  await sql`select pg_advisory_lock(${migrationLockId})`;
  const files = (await readdir(migrationsPath)).filter((file) => /^\d+_.*\.sql$/.test(file)).sort();
  for (const file of files) {
    const version = file.replace(/\.sql$/, "");
    const [existing] = await sql`select version from app.schema_migrations where version = ${version}`.catch(() => []);
    if (existing) continue;
    const migration = await readFile(`${migrationsPath}/${file}`, "utf8");
    await sql.begin(async (transaction) => {
      await transaction.unsafe(migration, [], { simple: true });
      // Record from the runner too, so a file that forgets its own INSERT is not re-applied.
      await transaction`
        insert into app.schema_migrations (version) values (${version})
        on conflict (version) do nothing
      `;
    });
    process.stdout.write(`Applied ${version}\n`);
  }
} finally {
  await sql`select pg_advisory_unlock(${migrationLockId})`.catch(() => undefined);
  await sql.end({ timeout: 5 });
}
