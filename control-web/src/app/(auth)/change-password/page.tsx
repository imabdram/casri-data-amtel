"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

export default function ChangePasswordPage() {
  const router = useRouter();
  const [pw, setPw] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    (async () => {
      try {
        const s = await api<{ authenticated: boolean; passwordChangeRequired?: boolean }>("/api/auth/session");
        if (!s.authenticated) router.replace("/sign-in");
        else if (!s.passwordChangeRequired) router.replace("/dashboard");
      } catch { router.replace("/sign-in"); }
    })();
  }, [router]);

  async function onChangePassword(e: FormEvent) {
    e.preventDefault();
    setError(""); setNotice("");
    if (pw.newPassword !== pw.confirmPassword) { setError("Passwords do not match."); return; }
    if (pw.newPassword.length < 10) { setError("New password must be at least 10 characters."); return; }
    setBusy(true);
    try {
      await api("/api/auth/change-password", { method: "POST", body: JSON.stringify({ currentPassword: pw.currentPassword, newPassword: pw.newPassword }) });
      setPw({ currentPassword: "", newPassword: "", confirmPassword: "" });
      router.replace("/dashboard");
      setNotice("Password updated.");
    } catch (err) { setError(err instanceof Error ? err.message : "Password change failed."); }
    finally { setBusy(false); }
  }

  return (
    <div className="login-card">
      <div className="brand"><div className="brand-mark">C</div><span>casri data amtel</span></div>
      <h1>Change password</h1>
      <p>You need to set a new password before continuing.</p>
      <form onSubmit={onChangePassword}>
        <div className="field"><label htmlFor="cur">Current password</label><input id="cur" type="password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} required /></div>
        <div className="field"><label htmlFor="new">New password</label><input id="new" type="password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} required minLength={10} /></div>
        <div className="field"><label htmlFor="con">Confirm password</label><input id="con" type="password" value={pw.confirmPassword} onChange={(e) => setPw({ ...pw, confirmPassword: e.target.value })} required minLength={10} /></div>
        {error && <div className="error" role="alert">{error}</div>}
        {notice && <div className="note">{notice}</div>}
        <div style={{ marginTop: 18, display: "flex", gap: 10 }}>
          <button className="btn primary" type="submit" disabled={busy}>{busy ? "Saving..." : "Save password"}</button>
          <button className="btn" type="button" onClick={async () => { await fetch("/api/auth/logout", { method: "POST" }); router.replace("/sign-in"); }}>Sign out</button>
        </div>
      </form>
    </div>
  );
}