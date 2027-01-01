import React from "react";
export function CasriStatusPill({ value }: { value: string }) {
  const v = String(value || "").toUpperCase();
  const cls = v.includes("SUCCESS") || v.includes("CONFIRMED") || v === "SENT" || v === "DONE" || v === "ACTIVE" ? "ok" : v.includes("FAIL") || v.includes("REJECT") || v === "EXPIRED" || v === "CANCELLED" ? "danger" : "warn";
  return <span className={"badge " + cls}>{value || "—"}</span>;
}