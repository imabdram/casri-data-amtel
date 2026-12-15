import postgres from "postgres";

const connectionString = process.env.DATABASE_URL;

export const db = connectionString
  ? postgres(connectionString, { max: 5, idle_timeout: 20, connect_timeout: 10, prepare: false })
  : null;

export function requireDatabase() {
  if (!db) throw new Error("Database is not configured.");
  return db;
}
