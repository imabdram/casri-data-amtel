"use client";

import { useCallback, useEffect, useState } from "react";
import { CasriScreenHeader } from "@/components/casri/CasriScreenHeader";
import { CasriEmptyState } from "@/components/casri/CasriEmptyState";

type Overview = { accountId: string; devices: { active: number; total: number }; sync: { totalEvents: number; latestEventAt: string | null }; counts: Record<string, number>; recentEvents: unknown[] };
type CommandRow = { id: string; type: string; status: string; created_at: string; error_message?: string | null };
type Device = { id: string; display_name: string; app_version: string; last_seen_at: string | null; revoked_at: string | null; amtelsend_ready: boolean };

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

export default function DashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [overview, setOverview] = useState<Overview | null>(null);
  const [devices, setDevices] = useState<Device[]>([]);
  const [commands, setCommands] = useState<CommandRow[]>([]);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  async function sendCommand(type: string, payload: unknown = {}, confirmText?: string) {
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
      const [o, d, c] = await Promise.all([api<Overview>("/api/dashboard/overview"), api<{ devices: Device[] }>("/api/control/devices"), api<{ commands: CommandRow[] }>("/api/control/commands")]);
      setOverview(o); setDevices(d.devices || []); setCommands(c.commands || []);
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const counts = overview?.counts || {};

  return (
    <div>
      <CasriScreenHeader title="casri data amtel" subtitle="Dashboard" actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : (
        <>
          <div className="grid stats" style={{ marginTop: 8 }}>
            <div className="card stat"><div className="stat-label">Customers</div><div className="stat-value">{counts.customer ?? 0}</div></div>
            <div className="card stat"><div className="stat-label">Transactions</div><div className="stat-value">{counts.transaction ?? 0}</div></div>
            <div className="card stat"><div className="stat-label">Unknown payments</div><div className="stat-value">{counts.unknown_payment ?? 0}</div></div>
            <div className="card stat"><div className="stat-label">Active devices</div><div className="stat-value">{overview?.devices.active ?? 0}</div><div className="stat-sub">Last sync: {overview?.sync.latestEventAt ? new Date(overview.sync.latestEventAt).toLocaleString() : "—"}</div></div>
          </div>
          <div className="card panel" style={{ marginTop: 14 }}>
            <div className="panel-head"><div><h2>Devices</h2><p>Connected phones.</p></div></div>
            {devices.length === 0 ? <CasriEmptyState text="No devices." /> : (
              <div className="table-wrap"><table><thead><tr><th>Device</th><th>Status</th><th>Last seen</th></tr></thead><tbody>
                {devices.map((d) => (
                  <tr key={d.id}>
                    <td><div style={{ fontWeight: 600 }}>{d.display_name || "Phone"}</div><div className="muted" style={{ fontSize: 12 }}>v{d.app_version || "?"}</div></td>
                    <td>{d.revoked_at ? <span className="badge danger">Removed</span> : <span className="badge ok">Active</span>}</td>
                    <td className="muted">{d.last_seen_at ? new Date(d.last_seen_at).toLocaleString() : "—"}</td>
                  </tr>
                ))}
              </tbody></table></div>
            )}
          </div>
          <div className="card panel" style={{ marginTop: 14 }}>
            <div className="panel-head"><div><h2>Control</h2><p>Send commands to your phone.</p></div></div>
            {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap", marginBottom: 12 }}>
              <button className="btn" disabled={busy} onClick={() => void sendCommand("sync_now")}>Sync now</button>
              <button className="btn" disabled={busy} onClick={() => void sendCommand("resync", {}, "Resync will ask the phone to resync. Continue?")}>Resync</button>
            </div>
            {commands.length === 0 ? <CasriEmptyState text="No commands yet" /> : (
              <div className="table-wrap"><table><thead><tr><th>When</th><th>Type</th><th>Status</th></tr></thead><tbody>
                {commands.slice(0, 8).map((c) => (
                  <tr key={c.id}>
                    <td className="muted">{new Date(c.created_at).toLocaleString()}</td>
                    <td>{c.type}</td>
                    <td>{c.status === "PENDING" || c.status === "CLAIMED" ? <span className="badge warn">{c.status}</span> : c.status === "DONE" || c.status === "APPLIED" ? <span className="badge ok">{c.status}</span> : <span className="badge danger">{c.status}</span>}</td>
                  </tr>
                ))}
              </tbody></table></div>
            )}
          </div>
          <div className="card panel" style={{ marginTop: 14 }}>
            <div className="panel-head"><div><h2>Balance</h2><p>Phone reports balances when it syncs.</p></div></div>
            <div className="empty">Not received yet</div>
          </div>
        </>
      )}
    </div>
  );
}