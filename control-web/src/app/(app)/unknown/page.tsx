"use client";

import { useCallback, useEffect, useState } from "react";
import { CasriScreenHeader } from "@/components/casri/CasriScreenHeader";
import { CasriEmptyState } from "@/components/casri/CasriEmptyState";

async function api<T>(url: string): Promise<T> {
  const r = await fetch(url, { cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

type Row = Record<string, unknown>;

function str(v: unknown) { return typeof v === "string" ? v : typeof v === "number" ? String(v) : v == null ? "" : ""; }
function fmtMoney(v: unknown) { const n = typeof v === "number" ? v : typeof v === "string" ? Number(v) : NaN; if (!Number.isFinite(n)) return "—"; return "$" + n.toFixed(2); }
function fmtDate(v: unknown) { const s = str(v); if (!s) return "—"; const d = new Date(s); if (Number.isNaN(d.getTime())) return s; return d.toLocaleString(); }

export default function UnknownPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [rows, setRows] = useState<Row[]>([]);

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=unknown_payment&limit=100");
      setRows(data.items || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  return (
    <div>
      <CasriScreenHeader title="Unknown payments" subtitle={`${rows.length} items`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : rows.length === 0 ? <CasriEmptyState text="No unknown payments" /> : (
        <div className="table-wrap"><table><thead><tr><th>When</th><th>Sender</th><th>Number</th><th>Amount</th><th>Status</th></tr></thead><tbody>
          {rows.map((r) => (
            <tr key={str(r.id)}>
              <td className="muted">{fmtDate(r.timestamp || r.updatedAt)}</td>
              <td>{str(r.senderName) || "—"}</td>
              <td className="mono">{str(r.payingNumber)}</td>
              <td>{fmtMoney(r.amount)}</td>
              <td>{r.isDismissed ? <span className="badge">Dismissed</span> : <span className="badge warn">New</span>}</td>
            </tr>
          ))}
        </tbody></table></div>
      )}
    </div>
  );
}