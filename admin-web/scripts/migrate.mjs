import { readdir, readFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import postgres from "postgres";

const databaseUrl = process.env.DATABASE_URL;
if (!databaseUrl) {
  throw new Error("DATABASE_URL is required. Keep it in your shell environment; never commit it.");
}

const migrationsPath = fileURLToPath(new URL("../../database/migrations/", import.meta.url));
const sql = postgres(databaseUrl, { max: 1, connect_timeout: 15, idle_timeout: 5 });

try {
  const files = (await readdir(migrationsPath)).filter((file) => /^\d+_.*\.sql$/.test(file)).sort();
  for (const file of files) {
    const version = file.replace(/\.sql$/, "");
    const [existing] = await sql`select version from app.schema_migrations where version = ${version}`.catch(() => []);
    if (existing) continue;
    const migration = await readFile(`${migrationsPath}/${file}`, "utf8");
    await sql.begin(async (transaction) => {
      await transaction.unsafe(migration, [], { simple: true });
    });
    process.stdout.write(`Applied ${version}\n`);
  }
} finally {
  await sql.end({ timeout: 5 });
}
