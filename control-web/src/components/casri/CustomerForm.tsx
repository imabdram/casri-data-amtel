"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { CasriScreenHeader } from "./CasriScreenHeader";

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

const PLANS = ["TANAAD_ZONE_1", "TANAAD_ZONE_2", "TANAAD_ZONE_3", "BUNDLE_1GB", "BUNDLE_2GB"];

export default function CustomerForm({ customerId }: { customerId?: string }) {
  const router = useRouter();
  const [loading, setLoading] = useState(!!customerId);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [form, setForm] = useState({ name: "", payingNumber: "", rechargeNumber: "", plan: "TANAAD_ZONE_1", isEnabled: true });

  useEffect(() => {
    if (!customerId) return;
    (async () => {
      try {
        const data = await api<{ items: Record<string, unknown>[] }>("/api/dashboard/data?type=customer&limit=500");
        const found = (data.items || []).find((r) => String(r.id) === customerId);
        if (found) setForm({
          name: String(found.name || ""),
          payingNumber: String(found.payingNumber || ""),
          rechargeNumber: String(found.rechargeNumber || ""),
          plan: String(found.plan || "TANAAD_ZONE_1"),
          isEnabled: found.isEnabled !== false,
        });
      } catch (e) { setError(e instanceof Error ? e.message : "Failed to load."); }
      finally { setLoading(false); }
    })();
  }, [customerId]);

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!form.name.trim() || !form.payingNumber.trim() || !form.rechargeNumber.trim()) {
      setError("Name and both numbers are required.");
      return;
    }
    setBusy(true); setError(""); setNotice("");
    try {
      await api("/api/control/commands", {
        method: "POST",
        body: JSON.stringify({
          type: "customer_upsert",
          payload: {
            id: customerId || undefined,
            name: form.name.trim(),
            payingNumber: form.payingNumber.trim(),
            rechargeNumber: form.rechargeNumber.trim(),
            plan: form.plan,
            isEnabled: form.isEnabled,
          },
          idempotencyKey: crypto.randomUUID(),
        }),
      });
      setNotice("Customer save sent to phone.");
      setTimeout(() => router.push("/customers"), 800);
    } catch (err) { setError(err instanceof Error ? err.message : "Action failed."); }
    finally { setBusy(false); }
  }

  if (loading) return <div className="loading">Loading...</div>;

  return (
    <div>
      <CasriScreenHeader title={customerId ? "Edit customer" : "Add customer"} subtitle="" actions={<button className="btn ghost" onClick={() => router.back()}>Close</button>} />
      {notice && <div className="pill" style={{ marginBottom: 10 }}>{notice}</div>}
      {error && <div className="error" role="alert">{error}</div>}
      <form onSubmit={onSubmit} className="card panel">
        <div className="field"><label>Name</label><input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required /></div>
        <div className="field"><label>Paying number</label><input value={form.payingNumber} onChange={(e) => setForm({ ...form, payingNumber: e.target.value })} required /></div>
        <div className="field"><label>Recharge number</label><input value={form.rechargeNumber} onChange={(e) => setForm({ ...form, rechargeNumber: e.target.value })} required /></div>
        <div className="field"><label>Plan</label>
          <select value={form.plan} onChange={(e) => setForm({ ...form, plan: e.target.value })}>
            {PLANS.map((p) => <option key={p} value={p}>{p}</option>)}
          </select>
        </div>
        <label style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 14 }}>
          <input type="checkbox" checked={form.isEnabled} onChange={(e) => setForm({ ...form, isEnabled: e.target.checked })} />
          <span>Active</span>
        </label>
        <div style={{ display: "flex", gap: 8 }}>
          <button className="btn primary" type="submit" disabled={busy}>{busy ? "Saving..." : "Save"}</button>
          <button className="btn" type="button" onClick={() => router.back()}>Cancel</button>
        </div>
      </form>
    </div>
  );
}