"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { CasriScreenHeader } from "@/components/casri/CasriScreenHeader";
import { CasriEmptyState } from "@/components/casri/CasriEmptyState";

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

const PLANS = ["ALL", "BASIC", "STANDARD", "PREMIUM"];

export default function CustomersPage() {
  const [tab, setTab] = useState<"customers" | "ignored">("customers");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [rows, setRows] = useState<Row[]>([]);
  const [ignored, setIgnored] = useState<Row[]>([]);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<"ALL" | "ACTIVE" | "PAUSED">("ALL");
  const [planFilter, setPlanFilter] = useState("ALL");
  const [sort, setSort] = useState("name");
  const [selected, setSelected] = useState<Row | null>(null);
  const [selectedTx, setSelectedTx] = useState<Row[]>([]);
  const [txLoading, setTxLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  async function sendCommand(type: string, payload: unknown, confirmText?: string) {
    if (confirmText && !window.confirm(confirmText)) return;
    setBusy(true); setNotice("");
    try {
      await api("/api/control/commands", { method: "POST", body: JSON.stringify({ type, payload, idempotencyKey: crypto.randomUUID() }) });
      setNotice("Command sent to phone.");
    } catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const [c, i] = await Promise.all([
        api<{ items: Row[] }>("/api/dashboard/data?type=customer&limit=500"),
        api<{ items: Row[] }>("/api/dashboard/data?type=ignored_number&limit=500"),
      ]);
      setRows(c.items || []);
      setIgnored(i.items || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const openCustomer = useCallback(async (r: Row) => {
    setSelected(r);
    setTxLoading(true);
    try {
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=transaction&limit=500");
      const id = str(r.id);
      const paying = str(r.payingNumber);
      setSelectedTx((data.items || []).filter((t) => str(t.customerId) === id || str(t.payingNumber) === paying).slice(0, 10));
    } catch { setSelectedTx([]); }
    finally { setTxLoading(false); }
  }, []);

  const filtered = useMemo(() => {
    let list = tab === "customers" ? rows : ignored;
    const q = search.trim().toLowerCase();
    if (q) list = list.filter((r) => [str(r.name), str(r.payingNumber), str(r.rechargeNumber)].join(" ").toLowerCase().includes(q));
    if (tab === "customers") {
      if (statusFilter === "ACTIVE") list = list.filter((r) => r.isEnabled !== false);
      if (statusFilter === "PAUSED") list = list.filter((r) => r.isEnabled === false);
      if (planFilter !== "ALL") list = list.filter((r) => str(r.plan).toUpperCase() === planFilter);
      list = [...list].sort((a, b) => {
        if (sort === "name") return str(a.name).localeCompare(str(b.name));
        if (sort === "recent") return str(b.updatedAt || b.createdAt).localeCompare(str(a.updatedAt || a.createdAt));
        return 0;
      });
    }
    return list;
  }, [tab, rows, ignored, search, statusFilter, planFilter, sort]);

  const txForCustomer = useMemo(() => {
    if (!selected) return [];
    return []; // populated below via transactions fetch not loaded here; keep simple
  }, [selected]);

  return (
    <div>
      <CasriScreenHeader title="Customers" subtitle={`${rows.length} customers`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      <div className="tabs" style={{ marginTop: 8 }}>
        <button className={"tab" + (tab === "customers" ? " active" : "")} onClick={() => setTab("customers")}>Customers ({rows.length})</button>
        <button className={"tab" + (tab === "ignored" ? " active" : "")} onClick={() => setTab("ignored")}>Ignored ({ignored.length})</button>
      </div>
      <div className="field"><input placeholder="Search number or name" value={search} onChange={(e) => setSearch(e.target.value)} /></div>
      {tab === "customers" && (
        <>
          <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 10 }}>
            <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value as "ALL" | "ACTIVE" | "PAUSED")} style={{ padding: "8px 10px", borderRadius: 10, border: "1px solid var(--line)" }}>
              <option value="ALL">All status</option>
              <option value="ACTIVE">Active</option>
              <option value="PAUSED">Paused</option>
            </select>
            <select value={planFilter} onChange={(e) => setPlanFilter(e.target.value)} style={{ padding: "8px 10px", borderRadius: 10, border: "1px solid var(--line)" }}>
              {PLANS.map((p) => <option key={p} value={p}>{p === "ALL" ? "All plans" : p}</option>)}
            </select>
            <select value={sort} onChange={(e) => setSort(e.target.value)} style={{ padding: "8px 10px", borderRadius: 10, border: "1px solid var(--line)" }}>
              <option value="name">Name A–Z</option>
              <option value="recent">Recently added</option>
            </select>
          </div>
          <div style={{ display: "flex", gap: 6, flexWrap: "wrap", marginBottom: 10 }}>
            {["ALL", "ACTIVE", "PAUSED"].map((s) => (
              <button key={s} className={"tab" + (statusFilter === s ? " active" : "")} onClick={() => setStatusFilter(s as "ALL" | "ACTIVE" | "PAUSED")}>{s === "ALL" ? "All" : s === "ACTIVE" ? "Active" : "Paused"}</button>
            ))}
            {PLANS.filter((p) => p !== "ALL").map((p) => (
              <button key={p} className={"tab" + (planFilter === p ? " active" : "")} onClick={() => setPlanFilter(planFilter === p ? "ALL" : p)}>{p}</button>
            ))}
          </div>
        </>
      )}
      {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : filtered.length === 0 ? <CasriEmptyState text={tab === "customers" ? "No customers" : "No ignored numbers"} /> : (
        <div className="table-wrap"><table><thead><tr>
          {tab === "customers" ? <><th>Name</th><th>Paying</th><th>Recharge</th><th>Plan</th><th>Debt</th><th>Status</th></> : <><th>Number</th><th>Name</th><th>Ignored at</th><th></th></>}
        </tr></thead><tbody>
          {tab === "customers" ? filtered.map((r) => (
            <tr key={str(r.id)} onClick={() => openCustomer(r)} style={{ cursor: "pointer" }}>
              <td style={{ fontWeight: 600 }}>{str(r.name)}</td>
              <td className="mono">{str(r.payingNumber)}</td>
              <td className="mono">{str(r.rechargeNumber)}</td>
              <td>{str(r.plan)}</td>
              <td>{fmtMoney(r.debtAmount)}</td>
              <td>{r.isEnabled === false ? <span className="badge warn">Paused</span> : <span className="badge ok">Active</span>}</td>
            </tr>
          )) : filtered.map((r) => (
            <tr key={str(r.id)}>
              <td className="mono">{str(r.normalizedNumber)}</td>
              <td>{str(r.senderName) || "—"}</td>
              <td className="muted">{fmtDate(r.ignoredAt || r.updatedAt)}</td>
              <td><button className="btn" disabled={busy} onClick={() => void sendCommand("ignored_number_change", { action: "remove", normalizedNumber: str(r.normalizedNumber) }, "Remove this ignored number on the phone?")}>Remove</button></td>
            </tr>
          ))}
        </tbody></table></div>
      )}

      {selected && (
        <div style={{ position: "fixed", inset: 0, background: "rgba(0,0,0,0.4)", display: "grid", placeItems: "center", zIndex: 50, padding: 16 }} onClick={() => setSelected(null)}>
          <div className="card panel" style={{ width: "100%", maxWidth: 480 }} onClick={(e) => e.stopPropagation()}>
            <div className="panel-head"><div><h2>{str(selected.name)}</h2><p>{str(selected.plan)} · {str(selected.payingNumber)} → {str(selected.rechargeNumber)}</p></div><button className="btn ghost" onClick={() => setSelected(null)}>Close</button></div>
            <div className="grid stats" style={{ gridTemplateColumns: "repeat(3,1fr)" }}>
              <div className="card stat"><div className="stat-label">Debt</div><div className="stat-value">{fmtMoney(selected.debtAmount)}</div></div>
              <div className="card stat"><div className="stat-label">Status</div><div className="stat-value" style={{ fontSize: 18 }}>{selected.isEnabled === false ? "Paused" : "Active"}</div></div>
              <div className="card stat"><div className="stat-label">Plan</div><div className="stat-value" style={{ fontSize: 18 }}>{str(selected.plan)}</div></div>
            </div>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap", margin: "12px 0" }}>
              <button className="btn primary" disabled={busy} onClick={() => {
                const amount = window.prompt(`Recharge amount for ${str(selected.name)} (${str(selected.rechargeNumber)}):`, "1");
                if (!amount) return;
                const n = Number(amount);
                if (!Number.isFinite(n) || n <= 0) return;
                void sendCommand("queue_recharge", { customerId: str(selected.id), amount: n }, `Send recharge $${n} to ${str(selected.name)} now? Executes on phone, expires in 20 minutes.`);
              }}>Recharge now</button>
            </div>
            <div style={{ marginTop: 12 }}>
              <div className="panel-head"><div><h2 style={{ fontSize: 15 }}>History</h2></div></div>
              {txLoading ? <div className="empty">Loading...</div> : selectedTx.length === 0 ? <div className="empty">No transactions</div> : (
                <div className="table-wrap"><table><thead><tr><th>When</th><th>Amount</th><th>Status</th></tr></thead><tbody>
                  {selectedTx.map((t) => (
                    <tr key={str(t.id)}><td className="muted">{fmtDate(t.timestamp || t.updatedAt)}</td><td>{fmtMoney(t.amount)}</td><td><span className="badge">{str(t.status)}</span></td></tr>
                  ))}
                </tbody></table></div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}