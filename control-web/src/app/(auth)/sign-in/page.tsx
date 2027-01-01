"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";

type Session = { authenticated: boolean; username?: string; email?: string; passwordChangeRequired?: boolean };

async function api<T>(url: string, options?: RequestInit): Promise<T> {
  const r = await fetch(url, { ...options, headers: { "Content-Type": "application/json", ...(options?.headers || {}) }, cache: "no-store" });
  const data = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error((data as { error?: string }).error || "Request failed.");
  return data as T;
}

export default function SignInPage() {
  const router = useRouter();
  const [checking, setChecking] = useState(true);
  const [login, setLogin] = useState({ identifier: "", password: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    (async () => {
      try {
        const s = await api<Session>("/api/auth/session");
        if (s.authenticated) {
          if (s.passwordChangeRequired) router.replace("/change-password");
          else router.replace("/dashboard");
        }
      } catch {}
      finally { setChecking(false); }
    })();
  }, [router]);

  async function onLogin(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setError("");
    try {
      const r = await api<{ ok: boolean; passwordChangeRequired: boolean }>("/api/auth/login", { method: "POST", body: JSON.stringify(login) });
      if (r.passwordChangeRequired) router.replace("/change-password");
      else router.replace("/dashboard");
      setLogin({ identifier: "", password: "" });
    } catch (err) { setError(err instanceof Error ? err.message : "Sign-in failed."); }
    finally { setBusy(false); }
  }

  if (checking) return <div className="loading">Loading...</div>;

  return (
    <div className="login-card">
      <div className="brand"><div className="brand-mark">C</div><span>casri data amtel</span></div>
      <h1>Sign in</h1>
      <p>Sign in to get started</p>
      <form onSubmit={onLogin}>
        <div className="field"><label htmlFor="identifier">Username or email</label><input id="identifier" autoComplete="username" value={login.identifier} onChange={(e) => setLogin({ ...login, identifier: e.target.value })} required /></div>
        <div className="field"><label htmlFor="password">Password</label><input id="password" type="password" autoComplete="current-password" value={login.password} onChange={(e) => setLogin({ ...login, password: e.target.value })} required /></div>
        {error && <div className="error" role="alert">{error}</div>}
        <div style={{ marginTop: 18 }}><button className="btn primary" type="submit" disabled={busy} style={{ width: "100%" }}>{busy ? "Signing in..." : "Sign in"}</button></div>
        <div className="note">Website control sends commands to your phone. The phone executes them.</div>
      </form>
    </div>
  );
}