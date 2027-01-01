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

export default function CustomersPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [rows, setRows] = useState<Row[]>([]);

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=customer&limit=200");
      setRows(data.items || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  return (
    <div>
      <CasriScreenHeader title="Customers" subtitle={`${rows.length} customers`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : rows.length === 0 ? <CasriEmptyState text="No customers" /> : (
        <div className="table-wrap"><table><thead><tr><th>Name</th><th>Paying</th><th>Recharge</th><th>Plan</th><th>Debt</th><th>Status</th></tr></thead><tbody>
          {rows.map((r) => (
            <tr key={str(r.id)}>
              <td style={{ fontWeight: 600 }}>{str(r.name)}</td>
              <td className="mono">{str(r.payingNumber)}</td>
              <td className="mono">{str(r.rechargeNumber)}</td>
              <td>{str(r.plan)}</td>
              <td>{fmtMoney(r.debtAmount)}</td>
              <td>{r.isEnabled === false ? <span className="badge warn">Paused</span> : <span className="badge ok">Active</span>}</td>
            </tr>
          ))}
        </tbody></table></div>
      )}
    </div>
  );
}