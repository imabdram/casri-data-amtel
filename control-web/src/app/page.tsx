"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";

type Session = { authenticated: boolean; username?: string; email?: string; accountId?: string; passwordChangeRequired?: boolean };
type Overview = {
  accountId: string;
  devices: { active: number; total: number };
  sync: { totalEvents: number; latestEventAt: string | null };
  counts: Record<string, number>;
  recentEvents: Array<{ sequence: number; entity_type: string; operation: string; entity_id: string; entity_version: number; created_at: string; device_id: string | null }>;
};
type Device = { id: string; display_name: string; app_version: string; last_seen_at: string | null; revoked_at: string | null; created_at: string; amtelsend_ready: boolean; sahal_sms_ready: boolean; mycash_sms_ready: boolean; evc_sms_ready: boolean; is_command_target?: boolean };
type CommandRow = { id: string; device_id: string | null; type: string; payload: unknown; status: string; created_by_username?: string; expires_at: string; created_at: string; completed_at?: string | null; error_message?: string | null; result?: unknown };

type DataType = "customer" | "transaction" | "unknown_payment" | "external_recharge" | "ignored_number" | "amtel_sales_event";
const DATA_TYPES: { key: DataType; label: string }[] = [
  { key: "customer", label: "Customers" },
  { key: "transaction", label: "Transactions" },
  { key: "unknown_payment", label: "Unknown payments" },
  { key: "external_recharge", label: "External recharges" },
  { key: "amtel_sales_event", label: "Amtel sales" },
  { key: "ignored_number", label: "Ignored numbers" },
];

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

function fmtDate(v: string | null | undefined) {
  if (!v) return "—";
  const d = new Date(v);
  if (Number.isNaN(d.getTime())) return v;
  return d.toLocaleString();
}
function fmtMoney(v: unknown) {
  const n = typeof v === "number" ? v : typeof v === "string" ? Number(v) : NaN;
  if (!Number.isFinite(n)) return "—";
  return "$" + n.toFixed(2);
}
function str(v: unknown) { return typeof v === "string" ? v : typeof v === "number" ? String(v) : v == null ? "" : ""; }

export default function Home() {
  const [checking, setChecking] = useState(true);
  const [session, setSession] = useState<Session>({ authenticated: false });
  const [login, setLogin] = useState({ identifier: "", password: "" });
  const [pw, setPw] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [overview, setOverview] = useState<Overview | null>(null);
  const [devices, setDevices] = useState<Device[]>([]);
  const [commands, setCommands] = useState<CommandRow[]>([]);
  const [settings, setSettings] = useState<Record<string, unknown>>({});
  const [dataType, setDataType] = useState<DataType>("customer");
  const [rows, setRows] = useState<Record<string, unknown>[]>([]);
  const [loadingRows, setLoadingRows] = useState(false);
  const [targetMode, setTargetMode] = useState<"auto" | "one" | "all_safe">("auto");
  const [targetDeviceId, setTargetDeviceId] = useState("");

  const loadDashboard = useCallback(async () => {
    const [o, d, c, s] = await Promise.all([
      api<Overview>("/api/dashboard/overview"),
      api<{ devices: Device[] }>("/api/control/devices"),
      api<{ commands: CommandRow[] }>("/api/control/commands"),
      api<{ settings: Record<string, unknown> }>("/api/control/settings"),
    ]);
    setOverview(o); setDevices(d.devices); setCommands(c.commands); setSettings(s.settings || {});
    const sel = d.devices.find((x) => x.is_command_target);
    const mode = s.settings?.command_target_mode === "all_safe" ? "all_safe" : sel ? "one" : "auto";
    setTargetMode(mode);
    setTargetDeviceId(sel?.id || "");
  }, []);

  const loadRows = useCallback(async (type: DataType) => {
    setLoadingRows(true);
    try {
      const data = await api<{ items: Record<string, unknown>[] }>(`/api/dashboard/data?type=${encodeURIComponent(type)}&limit=100`);
      setRows(data.items || []);
    } finally { setLoadingRows(false); }
  }, []);

  useEffect(() => { (async () => {
    try {
      const s = await api<Session>("/api/auth/session");
      setSession(s);
      if (s.authenticated && !s.passwordChangeRequired) await loadDashboard();
    } catch { setSession({ authenticated: false }); }
    finally { setChecking(false); }
  })(); }, [loadDashboard]);

  useEffect(() => {
    if (session.authenticated && !session.passwordChangeRequired) loadRows(dataType).catch((e) => setError(e.message));
  }, [session.authenticated, session.passwordChangeRequired, dataType, loadRows]);

  async function onLogin(e: FormEvent) {
    e.preventDefault(); setBusy(true); setError("");
    try {
      const r = await api<{ ok: boolean; passwordChangeRequired: boolean }>("/api/auth/login", { method: "POST", body: JSON.stringify(login) });
      const s = await api<Session>("/api/auth/session");
      setSession({ ...s, passwordChangeRequired: r.passwordChangeRequired });
      if (!r.passwordChangeRequired) await loadDashboard();
      setLogin({ identifier: "", password: "" });
    } catch (err) { setError(err instanceof Error ? err.message : "Sign-in failed."); }
    finally { setBusy(false); }
  }
  async function onChangePassword(e: FormEvent) {
    e.preventDefault(); setError(""); setNotice("");
    if (pw.newPassword !== pw.confirmPassword) { setError("Passwords do not match."); return; }
    setBusy(true);
    try {
      await api("/api/auth/change-password", { method: "POST", body: JSON.stringify({ currentPassword: pw.currentPassword, newPassword: pw.newPassword }) });
      setPw({ currentPassword: "", newPassword: "", confirmPassword: "" });
      setSession((s) => ({ ...s, passwordChangeRequired: false }));
      await loadDashboard(); setNotice("Password updated.");
    } catch (err) { setError(err instanceof Error ? err.message : "Password change failed."); }
    finally { setBusy(false); }
  }
  async function onLogout() { setBusy(true); try { await api("/api/auth/logout", { method: "POST" }); } catch {} setSession({ authenticated: false }); setBusy(false); }

  async function refreshAll() { setError(""); await loadDashboard(); await loadRows(dataType); }
  async function runAction(fn: () => Promise<void>, okMsg?: string) {
    setBusy(true); setError(""); setNotice("");
    try { await fn(); if (okMsg) setNotice(okMsg); await refreshAll(); }
    catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }
  async function sendCommand(type: string, payload: unknown = {}, confirmText?: string) {
    if (confirmText && !window.confirm(confirmText)) return;
    await runAction(async () => {
      await api("/api/control/commands", { method: "POST", body: JSON.stringify({ type, payload, idempotencyKey: crypto.randomUUID() }) });
    }, "Command sent to phone.");
  }
  async function cancelCommand(id: string) { await runAction(async () => { await api(`/api/control/commands/${id}`, { method: "DELETE" }); }, "Command cancelled."); }
  async function saveTarget() { await runAction(async () => { await api("/api/control/devices", { method: "POST", body: JSON.stringify({ mode: targetMode, deviceId: targetMode === "one" ? targetDeviceId : undefined }) }); }, "Command target saved."); }
  async function setSetting(key: string, value: boolean) { await runAction(async () => { await api("/api/control/settings", { method: "POST", body: JSON.stringify({ key, value }) }); }, "Setting saved."); }

  if (checking) return <div className="loading">Loading...</div>;

  if (!session.authenticated) {
    return (
      <div className="login">
        <form className="login-card" onSubmit={onLogin}>
          <div className="brand"><div className="brand-mark">C</div><span>casri data control</span></div>
          <h1>Sign in</h1>
          <p>Use the same username and password you use in the app. You can only control your own account.</p>
          <div className="field"><label htmlFor="identifier">Username or email</label><input id="identifier" autoComplete="username" value={login.identifier} onChange={(e) => setLogin({ ...login, identifier: e.target.value })} required /></div>
          <div className="field"><label htmlFor="password">Password</label><input id="password" type="password" autoComplete="current-password" value={login.password} onChange={(e) => setLogin({ ...login, password: e.target.value })} required /></div>
          {error && <div className="error" role="alert">{error}</div>}
          <div style={{ marginTop: 18 }}><button className="btn primary" type="submit" disabled={busy} style={{ width: "100%" }}>{busy ? "Signing in..." : "Sign in"}</button></div>
          <div className="note">Website control sends commands to your phone. The phone executes them.</div>
        </form>
      </div>
    );
  }

  if (session.passwordChangeRequired) {
    return (
      <div className="login">
        <form className="login-card" onSubmit={onChangePassword}>
          <div className="brand"><div className="brand-mark">C</div><span>casri data control</span></div>
          <h1>Change password</h1>
          <p>You need to set a new password before continuing.</p>
          <div className="field"><label htmlFor="cur">Current password</label><input id="cur" type="password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} required /></div>
          <div className="field"><label htmlFor="new">New password</label><input id="new" type="password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} required minLength={10} /></div>
          <div className="field"><label htmlFor="con">Confirm new password</label><input id="con" type="password" value={pw.confirmPassword} onChange={(e) => setPw({ ...pw, confirmPassword: e.target.value })} required minLength={10} /></div>
          {error && <div className="error" role="alert">{error}</div>}
          <div style={{ marginTop: 18, display: "flex", gap: 10 }}>
            <button className="btn primary" type="submit" disabled={busy}>{busy ? "Saving..." : "Save password"}</button>
            <button className="btn" type="button" onClick={onLogout}>Sign out</button>
          </div>
        </form>
      </div>
    );
  }

  const counts = overview?.counts || {};
  const activeDevices = devices.filter((d) => !d.revoked_at);

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand"><div className="brand-mark">C</div><span>casri data control</span></div>
        <div className="topbar-right">
          <span className="pill">Own account</span>
          <span className="user">{session.username || session.email}</span>
          <button className="btn ghost" onClick={onLogout} disabled={busy}>Sign out</button>
        </div>
      </header>

      <main className="wrap">
        <div className="page-head">
          <div>
            <h1>Control dashboard</h1>
          <p>See your synced data and send commands to your phone. Money commands go to one device and expire in 20 minutes.</p>
          </div>
          <button className="btn" onClick={() => runAction(async () => { await refreshAll(); })} disabled={busy}>Refresh</button>
        </div>

        {error && <div className="error" role="alert" style={{ marginBottom: 14 }}>{error}</div>}
        {notice && <div className="pill" style={{ marginBottom: 14 }}>{notice}</div>}

        <div className="grid stats">
          <div className="card stat"><div className="stat-label">Customers</div><div className="stat-value">{counts.customer ?? 0}</div><div className="stat-sub">Synced customer records</div></div>
          <div className="card stat"><div className="stat-label">Transactions</div><div className="stat-value">{counts.transaction ?? 0}</div><div className="stat-sub">Synced transactions</div></div>
          <div className="card stat"><div className="stat-label">Unknown payments</div><div className="stat-value">{counts.unknown_payment ?? 0}</div><div className="stat-sub">Need action</div></div>
          <div className="card stat"><div className="stat-label">Active devices</div><div className="stat-value">{overview?.devices.active ?? 0}</div><div className="stat-sub">Last sync: {fmtDate(overview?.sync.latestEventAt)}</div></div>
        </div>

        <div className="split" style={{ marginTop: 14 }}>
          <section className="card panel">
            <div className="panel-head"><div><h2>Data</h2><p>Synced records. Use actions to send commands to phone.</p></div></div>
            <div className="tabs">
              {DATA_TYPES.map((t) => (
                <button key={t.key} className={"tab" + (dataType === t.key ? " active" : "")} onClick={() => setDataType(t.key)}>
                  {t.label}{typeof counts[t.key] === "number" ? ` (${counts[t.key]})` : ""}
                </button>
              ))}
            </div>
            <div className="table-wrap">
              {loadingRows ? <div className="empty">Loading...</div> : rows.length === 0 ? <div className="empty">No records synced yet.</div> : (
                <DataTable type={dataType} rows={rows} onCommand={sendCommand} busy={busy} />
              )}
            </div>
          </section>

          <section className="card panel">
            <div className="panel-head"><div><h2>Control</h2><p>Commands are picked up by the phone when it syncs/checks in.</p></div></div>
            <div style={{ display: "grid", gap: 10, marginBottom: 16 }}>
              <div className="field" style={{ marginBottom: 0 }}>
                <label>Command target device</label>
                <select value={targetMode} onChange={(e) => setTargetMode(e.target.value as "auto" | "one" | "all_safe")} style={{ width: "100%", padding: "10px 12px", borderRadius: 10, border: "1px solid #d5dfe2" }}>
                  <option value="auto">Auto (last login/active device)</option>
                  <option value="one">One selected device</option>
                  <option value="all_safe">All active devices (safe commands only)</option>
                </select>
              </div>
              {targetMode === "one" && (
                <div className="field" style={{ marginBottom: 0 }}>
                  <label>Selected device</label>
                  <select value={targetDeviceId} onChange={(e) => setTargetDeviceId(e.target.value)} style={{ width: "100%", padding: "10px 12px", borderRadius: 10, border: "1px solid #d5dfe2" }}>
                    <option value="">Select device...</option>
                    {activeDevices.map((d) => <option key={d.id} value={d.id}>{d.display_name || "Phone"} ({d.app_version || "?"})</option>)}
                  </select>
                </div>
              )}
              <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
                <button className="btn" onClick={saveTarget} disabled={busy}>Save target</button>
                <button className="btn" onClick={() => sendCommand("sync_now")} disabled={busy}>Sync now</button>
                <button className="btn" onClick={() => sendCommand("resync", {}, "Resync will ask the phone to resync. Continue?")} disabled={busy}>Resync</button>
              </div>
                <div className="note">Money commands always go to one device only. No phone confirmation (your choice). Commands expire in 20 minutes.</div>
            </div>

            <div className="panel-head"><div><h2>Account settings</h2><p>Saved on website; phone applies when it checks in.</p></div></div>
            <div style={{ display: "grid", gap: 8, marginBottom: 16 }}>
              {[ ["master_enabled", "Master enabled"], ["review_before_send", "Review before send"], ["sound_enabled", "Sound enabled"], ["sync_enabled", "Sync enabled"] ].map(([key, label]) => (
                <label key={key} style={{ display: "flex", justifyContent: "space-between", gap: 12, alignItems: "center", padding: "10px 0", borderBottom: "1px solid #edf0f1" }}>
                  <span style={{ fontSize: 14 }}>{label}</span>
                  <input type="checkbox" checked={settings[key] === true} onChange={(e) => setSetting(key, e.target.checked)} disabled={busy} />
                </label>
              ))}
            </div>

            <div className="panel-head"><div><h2>Recent commands</h2><p>Status from phone acknowledgements.</p></div></div>
            {commands.length === 0 ? <div className="empty">No commands yet.</div> : (
              <div className="table-wrap">
                <table><thead><tr><th>When</th><th>Type</th><th>Status</th><th></th></tr></thead><tbody>
                  {commands.slice(0, 12).map((c) => (
                    <tr key={c.id}>
                      <td className="muted">{fmtDate(c.created_at)}</td>
                      <td><div style={{ fontWeight: 600 }}>{c.type}</div><div className="muted mono" style={{ fontSize: 11 }}>{c.device_id ? c.device_id.slice(0, 8) : "all/auto"}</div></td>
                      <td><StatusBadge value={c.status} />{c.error_message ? <div className="muted" style={{ fontSize: 11, marginTop: 4 }}>{c.error_message}</div> : null}</td>
                      <td>{(c.status === "PENDING" || c.status === "CLAIMED") ? <button className="btn" onClick={() => cancelCommand(c.id)} disabled={busy}>Cancel</button> : null}</td>
                    </tr>
                  ))}
                </tbody></table>
              </div>
            )}

            <div style={{ marginTop: 18 }}>
              <div className="panel-head"><div><h2>Devices</h2><p>Connected phones.</p></div></div>
              {devices.length === 0 ? <div className="empty">No devices.</div> : (
                <div className="table-wrap"><table><thead><tr><th>Device</th><th>Status</th><th>Last seen</th></tr></thead><tbody>
                  {devices.map((d) => (
                    <tr key={d.id}>
                      <td><div style={{ fontWeight: 600 }}>{d.display_name || "Phone"} {d.is_command_target ? <span className="badge ok">Target</span> : null}</div><div className="muted" style={{ fontSize: 12 }}>v{d.app_version || "?"}</div></td>
                      <td>{d.revoked_at ? <span className="badge danger">Removed</span> : <span className="badge ok">Active</span>}</td>
                      <td className="muted">{fmtDate(d.last_seen_at || d.created_at)}</td>
                    </tr>
                  ))}
                </tbody></table></div>
              )}
            </div>
          </section>
        </div>
      </main>
    </div>
  );
}

function DataTable({ type, rows, onCommand, busy }: { type: DataType; rows: Record<string, unknown>[]; onCommand: (type: string, payload: unknown, confirmText?: string) => Promise<void>; busy: boolean }) {
  if (type === "customer") {
    return <table><thead><tr><th>Name</th><th>Paying</th><th>Recharge</th><th>Plan</th><th>Debt</th><th>Status</th><th></th></tr></thead><tbody>{rows.map((r) => (
      <tr key={String(r.id)}>
        <td style={{ fontWeight: 600 }}>{str(r.name)}</td><td className="mono">{str(r.payingNumber)}</td><td className="mono">{str(r.rechargeNumber)}</td><td>{str(r.plan)}</td><td>{fmtMoney(r.debtAmount)}</td>
        <td>{r.isEnabled === false ? <span className="badge warn">Paused</span> : <span className="badge ok">Active</span>}</td>
        <td><button className="btn" disabled={busy} onClick={() => {
          const amount = window.prompt(`Recharge amount for ${str(r.name)} (${str(r.rechargeNumber)}):`, "1");
          if (!amount) return;
          const n = Number(amount);
          if (!Number.isFinite(n) || n <= 0) return alert("Invalid amount");
                                          void onCommand("queue_recharge", { customerId: str(r.id), amount: n }, `Send recharge $${n} to ${str(r.name)} now? Executes on phone (no confirmation), expires in 20 minutes.`);
        }}>Recharge</button></td>
      </tr>
    ))}</tbody></table>;
  }
  if (type === "transaction") {
    return <table><thead><tr><th>When</th><th>Customer</th><th>Amount</th><th>Status</th><th></th></tr></thead><tbody>{rows.map((r) => (
      <tr key={String(r.id)}>
        <td className="muted">{fmtDate(str(r.timestamp) || str(r.updatedAt))}</td>
        <td><div style={{ fontWeight: 600 }}>{str(r.customerName)}</div><div className="muted mono" style={{ fontSize: 12 }}>{str(r.payingNumber)}</div></td>
        <td>{fmtMoney(r.amount)}</td><td><StatusBadge value={str(r.status)} /></td>
        <td style={{ display: "flex", gap: 6, flexWrap: "wrap" }}>
          <button className="btn" disabled={busy} onClick={() => void onCommand("review_action", { transactionId: str(r.id), action: "retry" }, "Send RETRY command to phone?")}>Retry</button>
          <button className="btn" disabled={busy} onClick={() => void onCommand("review_action", { transactionId: str(r.id), action: "approve" }, "Send APPROVE command to phone?")}>Approve</button>
        </td>
      </tr>
    ))}</tbody></table>;
  }
  if (type === "unknown_payment") {
    return <table><thead><tr><th>When</th><th>Sender</th><th>Number</th><th>Amount</th><th>Status</th><th></th></tr></thead><tbody>{rows.map((r) => (
      <tr key={String(r.id)}>
        <td className="muted">{fmtDate(str(r.timestamp) || str(r.updatedAt))}</td><td>{str(r.senderName) || "—"}</td><td className="mono">{str(r.payingNumber)}</td><td>{fmtMoney(r.amount)}</td>
        <td>{r.isDismissed ? <span className="badge">Dismissed</span> : <span className="badge warn">New</span>}</td>
        <td>{!r.isDismissed ? <button className="btn" disabled={busy} onClick={() => void onCommand("unknown_payment_resolve", { unknownPaymentId: str(r.id), action: "dismiss" }, "Dismiss this unknown payment on the phone?")}>Dismiss</button> : null}</td>
      </tr>
    ))}</tbody></table>;
  }
  if (type === "external_recharge") {
    return <table><thead><tr><th>When</th><th>Number</th><th>Amount</th><th>New balance</th><th>Ref</th></tr></thead><tbody>{rows.map((r) => (
      <tr key={String(r.id)}><td className="muted">{fmtDate(str(r.timestamp) || str(r.updatedAt))}</td><td className="mono">{str(r.rechargeNumber)}</td><td>{fmtMoney(r.amount)}</td><td>{fmtMoney(r.newEvcBalance)}</td><td className="mono">{str(r.confirmationRef)}</td></tr>
    ))}</tbody></table>;
  }
  if (type === "amtel_sales_event") {
    return <table><thead><tr><th>When</th><th>Amount</th><th>Type</th><th>Number</th><th>Ref</th></tr></thead><tbody>{rows.map((r) => (
      <tr key={String(r.id)}><td className="muted">{fmtDate(str(r.timestamp) || str(r.updatedAt))}</td><td>{fmtMoney(r.amount)}</td><td>{r.isReversal ? <span className="badge warn">Reversal</span> : <span className="badge ok">Sale</span>}</td><td className="mono">{str(r.rechargeNumber) || "—"}</td><td className="mono">{str(r.eventRef)}</td></tr>
    ))}</tbody></table>;
  }
  return <table><thead><tr><th>Number</th><th>Name</th><th>Ignored at</th></tr></thead><tbody>{rows.map((r) => (
    <tr key={String(r.id)}><td className="mono">{str(r.normalizedNumber)}</td><td>{str(r.senderName) || "—"}</td><td className="muted">{fmtDate(str(r.ignoredAt) || str(r.updatedAt))}</td></tr>
  ))}</tbody></table>;
}

function StatusBadge({ value }: { value: string }) {
  const v = String(value || "").toUpperCase();
  const cls = v.includes("SUCCESS") || v.includes("CONFIRMED") || v === "SENT" || v === "DONE" || v === "ACTIVE" ? "ok" : v.includes("FAIL") || v.includes("REJECT") || v === "EXPIRED" || v === "CANCELLED" ? "danger" : "warn";
  return <span className={"badge " + cls}>{value || "—"}</span>;
}
