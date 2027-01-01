"use client";

import { useCallback, useEffect, useState } from "react";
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

export default function DebtPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [rows, setRows] = useState<Row[]>([]);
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
      const data = await api<{ items: Row[] }>("/api/dashboard/data?type=customer&limit=500");
      setRows((data.items || []).filter((r) => {
        const n = typeof r.debtAmount === "number" ? r.debtAmount : Number(r.debtAmount);
        return Number.isFinite(n) && n > 0;
      }));
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const total = rows.reduce((s, r) => s + (typeof r.debtAmount === "number" ? r.debtAmount : Number(r.debtAmount) || 0), 0);
  const highest = rows.reduce<Row | null>((a, r) => {
    if (!a) return r;
    const av = typeof a.debtAmount === "number" ? a.debtAmount : Number(a.debtAmount) || 0;
    const rv = typeof r.debtAmount === "number" ? r.debtAmount : Number(r.debtAmount) || 0;
    return rv > av ? r : a;
  }, null);

  return (
    <div>
      <CasriScreenHeader title="Debt" subtitle={`${rows.length} debtors`} actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : (
        <>
          <div className="grid stats" style={{ marginTop: 8 }}>
            <div className="card stat"><div className="stat-label">Total debt</div><div className="stat-value">{fmtMoney(total)}</div></div>
            <div className="card stat"><div className="stat-label">Customers</div><div className="stat-value">{rows.length}</div></div>
            <div className="card stat"><div className="stat-label">Average</div><div className="stat-value">{fmtMoney(rows.length ? total / rows.length : 0)}</div></div>
            <div className="card stat"><div className="stat-label">Highest</div><div className="stat-value">{highest ? fmtMoney(highest.debtAmount) : "—"}</div><div className="stat-sub">{highest ? str(highest.name) : ""}</div></div>
          </div>
          {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
          {rows.length === 0 ? <CasriEmptyState text="No debt" /> : (
            <div className="card panel" style={{ marginTop: 14 }}>
              <div className="table-wrap"><table><thead><tr><th>Name</th><th>Plan</th><th>Paying</th><th>Debt</th><th></th></tr></thead><tbody>
                {rows.map((r) => (
                  <tr key={str(r.id)}>
                    <td style={{ fontWeight: 600 }}>{str(r.name)}</td>
                    <td>{str(r.plan)}</td>
                    <td className="mono">{str(r.payingNumber)}</td>
                    <td>{fmtMoney(r.debtAmount)}</td>
                    <td style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
                      <button className="btn" disabled={busy} onClick={() => {
                        const amount = window.prompt(`Payment amount for ${str(r.name)}:`, "1");
                        if (!amount) return;
                        const n = Number(amount);
                        if (!Number.isFinite(n) || n <= 0) return;
                        void sendCommand("debt_action", { customerId: str(r.id), action: "record_payment", amount: n }, `Record payment $${n} for ${str(r.name)} on the phone?`);
                      }}>Pay</button>
                      <button className="btn" disabled={busy} onClick={() => {
                        const amount = window.prompt(`New debt balance for ${str(r.name)}:`, str(r.debtAmount));
                        if (amount == null) return;
                        const n = Number(amount);
                        if (!Number.isFinite(n) || n < 0) return;
                        void sendCommand("debt_action", { customerId: str(r.id), action: "set_balance", amount: n }, `Set debt to $${n} for ${str(r.name)} on the phone?`);
                      }}>Set</button>
                    </td>
                  </tr>
                ))}
              </tbody></table></div>
            </div>
          )}
        </>
      )}
    </div>
  );
}