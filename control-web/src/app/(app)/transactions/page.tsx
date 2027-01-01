"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { CasriScreenHeader } from "@/components/casri/CasriScreenHeader";
import { CasriEmptyState } from "@/components/casri/CasriEmptyState";
import { CasriStatusPill } from "@/components/casri/CasriStatusPill";

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

type Row = Record<string, unknown>;
function str(v: unknown) { return typeof v === "string" ? v : typeof v === "number" ? String(v) : v == null ? "" : ""; }
function fmtMoney(v: unknown) { const n = typeof v === "number" ? v : typeof v === "string" ? Number(v) : NaN; if (!Number.isFinite(n)) return "—"; return "$" + n.toFixed(2); }
function fmtDate(v: unknown) { const s = str(v); if (!s) return "—"; const d = new Date(s); if (Number.isNaN(d.getTime())) return s; return d.toLocaleString(); }

export default function TransactionsPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [rows, setRows] = useState<Row[]>([]);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("ALL");
  const [selected, setSelected] = useState<Row | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  async function sendCommand(type: string, payload: unknown, confirmText?: string) {
    if (confirmText && !window.confirm(confirmText)) return;
    setBusy(true); setNotice("");
    try {
      await api("/api/control/commands", { method: "POST", body: JSON.stringify({ type, payload, idempotencyKey: crypto.randomUUID() }) });
      setNotice("Command sent to phone.");
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=transaction&limit=200");
      setRows(data.items || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const filtered = useMemo(() => {
    let list = rows;
    const q = search.trim().toLowerCase();
    if (q) list = list.filter((r) => [str(r.customerName), str(r.payingNumber), str(r.rechargeNumber)].join(" ").toLowerCase().includes(q));
    if (status !== "ALL") list = list.filter((r) => str(r.status).toUpperCase() === status);
    return list;
  }, [rows, search, status]);

  return (
    <div>
      <CasriScreenHeader title="Transactions" subtitle={`${filtered.length} of ${rows.length}`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      <div className="field"><input placeholder="Search customer or number" value={search} onChange={(e) => setSearch(e.target.value)} /></div>
      <div style={{ display: "flex", gap: 6, flexWrap: "wrap", marginBottom: 10 }}>
        {["ALL", "CONFIRMED", "SENT", "QUEUED", "FAILED", "UNCERTAIN", "MANUAL_REVIEW", "DISMISSED"].map((s) => (
          <button key={s} className={"tab" + (status === s ? " active" : "")} onClick={() => setStatus(status === s ? "ALL" : s)}>{s === "ALL" ? "All" : s}</button>
        ))}
      </div>
      {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : filtered.length === 0 ? <CasriEmptyState text="No transactions" /> : (
        <div className="table-wrap"><table><thead><tr><th>When</th><th>Customer</th><th>Amount</th><th>Status</th></tr></thead><tbody>
          {filtered.map((r) => (
            <tr key={str(r.id)} onClick={() => setSelected(r)} style={{ cursor: "pointer" }}>
              <td className="muted">{fmtDate(r.timestamp || r.updatedAt)}</td>
              <td><div style={{ fontWeight: 600 }}>{str(r.customerName)}</div><div className="muted mono" style={{ fontSize: 12 }}>{str(r.payingNumber)}</div></td>
              <td>{fmtMoney(r.amount)}</td>
              <td><CasriStatusPill value={str(r.status)} /></td>
            </tr>
          ))}
        </tbody></table></div>
      )}

      {selected && (
        <div style={{ position: "fixed", inset: 0, background: "rgba(0,0,0,0.4)", display: "grid", placeItems: "center", zIndex: 50, padding: 16 }} onClick={() => setSelected(null)}>
          <div className="card panel" style={{ width: "100%", maxWidth: 480 }} onClick={(e) => e.stopPropagation()}>
            <div className="panel-head"><div><h2>{str(selected.customerName) || "Transaction"}</h2><p>{fmtMoney(selected.amount)}</p></div><button className="btn ghost" onClick={() => setSelected(null)}>Close</button></div>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 10 }}>
              {(str(selected.status).toUpperCase() === "FAILED" || str(selected.status).toUpperCase() === "UNCERTAIN") && <button className="btn" disabled={busy} onClick={() => void sendCommand("review_action", { transactionId: str(selected.id), action: "retry" }, "Send RETRY command to phone?")}>Retry</button>}
              {str(selected.status).toUpperCase() === "MANUAL_REVIEW" && <button className="btn primary" disabled={busy} onClick={() => void sendCommand("review_action", { transactionId: str(selected.id), action: "approve" }, "Send APPROVE command to phone?")}>Approve & Send</button>}
              <button className="btn" disabled={busy} onClick={() => void sendCommand("dismiss_transaction", { transactionId: str(selected.id) }, "Dismiss this transaction on the phone?")}>Dismiss</button>
            </div>
            <div style={{ display: "grid", gap: 8, fontSize: 14 }}>
              <div><span className="muted">Status: </span><CasriStatusPill value={str(selected.status)} /></div>
              <div><span className="muted">Provider: </span>{str(selected.provider) || "—"}</div>
              <div><span className="muted">Plan: </span>{str(selected.plan) || "—"}</div>
              <div><span className="muted">Paying: </span><span className="mono">{str(selected.payingNumber)}</span></div>
              <div><span className="muted">Recharge: </span><span className="mono">{str(selected.rechargeNumber)}</span></div>
              <div><span className="muted">When: </span>{fmtDate(selected.timestamp || selected.updatedAt)}</div>
              {selected.amtelConfirmationRef ? <div><span className="muted">Ref: </span><span className="mono">{str(selected.amtelConfirmationRef)}</span></div> : null}
              {selected.errorMessage ? <div><span className="muted">Error: </span>{str(selected.errorMessage)}</div> : null}
            </div>
            <div className="note">Actions (retry, approve, dismiss) are added in Phase 3.</div>
          </div>
        </div>
      )}
    </div>
  );
}