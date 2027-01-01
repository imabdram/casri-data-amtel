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

const SETTINGS: { key: string; label: string }[] = [
  { key: "master_enabled", label: "Master enabled" },
  { key: "review_before_send", label: "Review before send" },
  { key: "sound_enabled", label: "Sound enabled" },
  { key: "sync_enabled", label: "Sync enabled" },
];

export default function SettingsPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [settings, setSettings] = useState<Record<string, unknown>>({});
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true); setError("");
    try {
      const data = await api<{ settings: Record<string, unknown> }>("/api/control/settings");
      setSettings(data.settings || {});
    } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function setSetting(key: string, value: boolean) {
    setBusy(true); setNotice("");
    try {
      await api("/api/control/settings", { method: "POST", body: JSON.stringify({ key, value }) });
      setSettings((s) => ({ ...s, [key]: value }));
      setNotice("Setting saved.");
    } catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }

  async function sendCommand(type: string) {
    setBusy(true); setNotice("");
    try {
      await api("/api/control/commands", { method: "POST", body: JSON.stringify({ type, payload: {}, idempotencyKey: crypto.randomUUID() }) });
      setNotice("Command sent to phone.");
    } catch (e) { setError(e instanceof Error ? e.message : "Action failed."); }
    finally { setBusy(false); }
  }

  return (
    <div>
      <CasriScreenHeader title="Settings" subtitle="Account settings" actions={<button className="btn" onClick={load} disabled={loading}>Refresh</button>} />
      {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      {loading ? <div className="loading" style={{ minHeight: 200 }}>Loading...</div> : (
        <>
          <div className="card panel">
            <div className="panel-head"><div><h2>Account settings</h2><p>Saved on website; phone applies when it checks in.</p></div></div>
            <div style={{ display: "grid", gap: 8 }}>
              {SETTINGS.map(({ key, label }) => (
                <label key={key} style={{ display: "flex", justifyContent: "space-between", gap: 12, alignItems: "center", padding: "10px 0", borderBottom: "1px solid var(--line)" }}>
                  <span style={{ fontSize: 14 }}>{label}</span>
                  <input type="checkbox" checked={settings[key] === true} onChange={(e) => void setSetting(key, e.target.checked)} disabled={busy} />
                </label>
              ))}
            </div>
          </div>
          <div className="card panel" style={{ marginTop: 14 }}>
            <div className="panel-head"><div><h2>Phone actions</h2><p>Commands picked up when the phone syncs.</p></div></div>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
              <button className="btn" disabled={busy} onClick={() => void sendCommand("sync_now")}>Sync now</button>
              <button className="btn" disabled={busy} onClick={() => void sendCommand("resync")}>Resync</button>
            </div>
          </div>
          <div className="card panel" style={{ marginTop: 14 }}>
            <div className="panel-head"><div><h2>Device-only</h2><p>Set on the phone.</p></div></div>
            <CasriEmptyState text="SIM, PIN, app lock and permissions are set on the phone." />
          </div>
        </>
      )}
    </div>
  );
}