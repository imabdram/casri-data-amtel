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

type Device = { id: string; display_name: string; app_version: string; last_seen_at: string | null; revoked_at: string | null; is_command_target?: boolean };

export default function AccountPage() {
  const [checking, setChecking] = useState(true);
  const [session, setSession] = useState<{ authenticated: boolean; username?: string; email?: string; accountId?: string; passwordChangeRequired?: boolean }>({ authenticated: false });
  const [devices, setDevices] = useState<Device[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [login, setLogin] = useState({ identifier: "", password: "" });
  const [pw, setPw] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });

  const load = useCallback(async () => {
    try {
      const s = await api<typeof session>("/api/auth/session");
      setSession(s);
      if (s.authenticated && !s.passwordChangeRequired) {
        const d = await api<{ devices: Device[] }>("/api/control/devices");
        setDevices(d.devices || []);
      }
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setChecking(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function onLogin(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError("");
    try {
      const r = await api<{ ok: boolean; passwordChangeRequired: boolean }>("/api/auth/login", { method: "POST", body: JSON.stringify(login) });
      const s = await api<typeof session>("/api/auth/session");
      setSession({ ...s, passwordChangeRequired: r.passwordChangeRequired });
      setLogin({ identifier: "", password: "" });
      if (!r.passwordChangeRequired) await load();
    } catch (err) { setError(err instanceof Error ? err.message : "Sign-in failed."); }
    finally { setBusy(false); }
  }

  async function onChangePassword(e: React.FormEvent) {
    e.preventDefault(); setError(""); setNotice("");
    if (pw.newPassword !== pw.confirmPassword) { setError("Passwords do not match."); return; }
    if (pw.newPassword.length < 10) { setError("New password must be at least 10 characters."); return; }
    setBusy(true);
    try {
      await api("/api/auth/change-password", { method: "POST", body: JSON.stringify({ currentPassword: pw.currentPassword, newPassword: pw.newPassword }) });
      setPw({ currentPassword: "", newPassword: "", confirmPassword: "" });
      setSession((s) => ({ ...s, passwordChangeRequired: false }));
      setNotice("Password updated.");
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : "Password change failed."); }
    finally { setBusy(false); }
  }

  async function onLogout() {
    setBusy(true);
    try { await api("/api/auth/logout", { method: "POST" }); } catch {}
    setSession({ authenticated: false }); setDevices([]); setBusy(false);
  }

  async function sendCommand(type: string) {
    setBusy(true); setNotice("");
    try {
      await api("/api/control/commands", { method: "POST", body: JSON.stringify({ type, payload: {}, idempotencyKey: crypto.randomUUID() }) });
      setNotice("Command sent to phone.");
    } catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }

  if (checking) return <div className="loading">Loading...</div>;

  if (!session.authenticated) {
    return (
      <div>
        <CasriScreenHeader title="Account" subtitle="Sign in" />
        <div className="login-card" style={{ maxWidth: 440 }}>
          <form onSubmit={onLogin}>
            <div className="field"><label>Username or email</label><input value={login.identifier} onChange={(e) => setLogin({ ...login, identifier: e.target.value })} required /></div>
            <div className="field"><label>Password</label><input type="password" value={login.password} onChange={(e) => setLogin({ ...login, password: e.target.value })} required /></div>
            {error && <div className="error" role="alert">{error}</div>}
            <div style={{ marginTop: 18 }}><button className="btn primary" type="submit" disabled={busy} style={{ width: "100%" }}>{busy ? "Signing in..." : "Sign in"}</button></div>
          </form>
        </div>
      </div>
    );
  }

  if (session.passwordChangeRequired) {
    return (
      <div>
        <CasriScreenHeader title="Account" subtitle="Change password" />
        <div className="login-card" style={{ maxWidth: 440 }}>
          <form onSubmit={onChangePassword}>
            <div className="field"><label>Current password</label><input type="password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} required /></div>
            <div className="field"><label>New password</label><input type="password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} required minLength={10} /></div>
            <div className="field"><label>Confirm password</label><input type="password" value={pw.confirmPassword} onChange={(e) => setPw({ ...pw, confirmPassword: e.target.value })} required minLength={10} /></div>
            {error && <div className="error" role="alert">{error}</div>}
            {notice && <div className="note">{notice}</div>}
            <div style={{ marginTop: 18, display: "flex", gap: 10 }}>
              <button className="btn primary" type="submit" disabled={busy}>{busy ? "Saving..." : "Save password"}</button>
              <button className="btn" type="button" onClick={onLogout}>Sign out</button>
            </div>
          </form>
        </div>
      </div>
    );
  }

  return (
    <div>
      <CasriScreenHeader title="Account" subtitle={session.username || session.email || ""} actions={<button className="btn" onClick={onLogout} disabled={busy}>Sign out</button>} />
      {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      <div className="card panel">
        <div className="panel-head"><div><h2>Account details</h2></div></div>
        <div style={{ display: "grid", gap: 6, fontSize: 14 }}>
          <div><span className="muted">Name: </span>{session.username || "—"}</div>
          <div><span className="muted">Email: </span>{session.email || "—"}</div>
          <div><span className="muted">Account: </span>{session.accountId || "—"}</div>
        </div>
      </div>
      <div className="card panel" style={{ marginTop: 14 }}>
        <div className="panel-head"><div><h2>Devices</h2><p>Connected phones.</p></div></div>
        {devices.length === 0 ? <CasriEmptyState text="No devices" /> : (
          <div className="table-wrap"><table><thead><tr><th>Device</th><th>Status</th><th>Last seen</th></tr></thead><tbody>
            {devices.map((d) => (
              <tr key={d.id}>
                <td><div style={{ fontWeight: 600 }}>{d.display_name || "Phone"} {d.is_command_target ? <span className="badge ok">Target</span> : null}</div><div className="muted" style={{ fontSize: 12 }}>v{d.app_version || "?"}</div></td>
                <td>{d.revoked_at ? <span className="badge danger">Removed</span> : <span className="badge ok">Active</span>}</td>
                <td className="muted">{d.last_seen_at ? new Date(d.last_seen_at).toLocaleString() : "—"}</td>
              </tr>
            ))}
          </tbody></table></div>
        )}
      </div>
      <div className="card panel" style={{ marginTop: 14 }}>
        <div className="panel-head"><div><h2>Sync</h2></div></div>
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
          <button className="btn" disabled={busy} onClick={() => void sendCommand("sync_now")}>Sync now</button>
          <button className="btn" disabled={busy} onClick={() => void sendCommand("resync")}>Resync</button>
        </div>
      </div>
    </div>
  );
}