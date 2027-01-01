"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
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
  const [search, setSearch] = useState("");
  const [provider, setProvider] = useState("ALL");

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=unknown_payment&limit=200");
      setRows(data.items || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const filtered = useMemo(() => {
    let list = rows;
    const q = search.trim().toLowerCase();
    if (q) list = list.filter((r) => [str(r.senderName), str(r.payingNumber)].join(" ").toLowerCase().includes(q));
    if (provider !== "ALL") list = list.filter((r) => str(r.provider).toUpperCase() === provider);
    return list;
  }, [rows, search, provider]);

  const providers = useMemo(() => Array.from(new Set(rows.map((r) => str(r.provider).toUpperCase()).filter(Boolean))), [rows]);

  return (
    <div>
      <CasriScreenHeader title="Unknown payments" subtitle={`${filtered.length} of ${rows.length}`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      <div className="field"><input placeholder="Search number or name" value={search} onChange={(e) => setSearch(e.target.value)} /></div>
      <div style={{ display: "flex", gap: 6, flexWrap: "wrap", marginBottom: 10 }}>
        <button className={"tab" + (provider === "ALL" ? " active" : "")} onClick={() => setProvider("ALL")}>All</button>
        {providers.map((p) => <button key={p} className={"tab" + (provider === p ? " active" : "")} onClick={() => setProvider(provider === p ? "ALL" : p)}>{p}</button>)}
      </div>
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : filtered.length === 0 ? <CasriEmptyState text="No unknown payments" /> : (
        <div className="table-wrap"><table><thead><tr><th>When</th><th>Sender</th><th>Number</th><th>Amount</th><th>Status</th></tr></thead><tbody>
          {filtered.map((r) => (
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