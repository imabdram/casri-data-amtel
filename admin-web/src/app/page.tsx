"use client";

import { FormEvent, Fragment, useCallback, useEffect, useState } from "react";

type Operator = {
  id: string;
  username: string;
  email: string;
  status: "invited" | "active" | "suspended";
  passwordChangeRequired: boolean;
  createdAt: string;
  activeDevices: number;
};

type Summary = { accounts: { total: number; active: number }; activeDevices: number };
type RegisteredDevice = {
  id: string;
  displayName: string;
  appVersion: string;
  amtelSendReady: boolean;
  sahalSmsReady: boolean;
  mycashSmsReady: boolean;
  evcSmsReady: boolean;
  lastSeenAt: string | null;
  revokedAt: string | null;
};

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25_000);
  try {
    const response = await fetch(url, {
      ...options,
      headers: { "Content-Type": "application/json", ...options?.headers },
      cache: "no-store",
      signal: controller.signal,
    });
    const result = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(result.error || "Request failed. Please try again.");
    return result as T;
  } catch (cause) {
    if (cause instanceof Error && cause.name === "AbortError") {
      throw new Error("The request timed out. Please try again.");
    }
    throw cause;
  } finally {
    clearTimeout(timeout);
  }
}

export default function Home() {
  const [authenticated, setAuthenticated] = useState(false);
  const [passwordChangeRequired, setPasswordChangeRequired] = useState(false);
  const [checking, setChecking] = useState(true);
  const [username, setUsername] = useState("");
  const [operators, setOperators] = useState<Operator[]>([]);
  const [devicesByOperator, setDevicesByOperator] = useState<Record<string, RegisteredDevice[]>>({});
  const [expandedOperatorId, setExpandedOperatorId] = useState<string | null>(null);
  const [loadingDevicesFor, setLoadingDevicesFor] = useState<string | null>(null);
  const [resetTarget, setResetTarget] = useState<Operator | null>(null);
  const [resetForm, setResetForm] = useState({ initialPassword: "", confirmPassword: "" });
  const [resetBusy, setResetBusy] = useState(false);
  const [resetError, setResetError] = useState("");
  const [summary, setSummary] = useState<Summary | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [login, setLogin] = useState({ identifier: "", password: "" });
  const [operatorForm, setOperatorForm] = useState({ username: "", email: "", name: "", initialPassword: "", confirmPassword: "" });
  const [passwordForm, setPasswordForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const loadDashboard = useCallback(async () => {
    const session = await request<{ authenticated: boolean; username: string; passwordChangeRequired: boolean }>("/api/auth/session");
    setUsername(session.username);
    setAuthenticated(true);
    setPasswordChangeRequired(session.passwordChangeRequired);
    if (session.passwordChangeRequired) return;
    const [operatorData, overview] = await Promise.all([
      request<{ operators: Operator[] }>("/api/admin/operators"),
      request<Summary>("/api/admin/overview"),
    ]);
    setOperators(operatorData.operators);
    setSummary(overview);
    setAuthenticated(true);
  }, []);

  useEffect(() => {
    loadDashboard().catch(() => setAuthenticated(false)).finally(() => setChecking(false));
  }, [loadDashboard]);

  async function signIn(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await request("/api/auth/login", { method: "POST", body: JSON.stringify(login) });
      await loadDashboard();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Unable to sign in.");
    } finally {
      setBusy(false);
    }
  }

  async function createOperator(event: FormEvent) {
    event.preventDefault();
    setError("");
    setNotice("");
    if (operatorForm.initialPassword !== operatorForm.confirmPassword) {
      setError("The initial passwords do not match.");
      return;
    }
    setBusy(true);
    try {
      const result = await request<{ message: string }>("/api/admin/operators", {
        method: "POST",
        body: JSON.stringify({ username: operatorForm.username, email: operatorForm.email, name: operatorForm.name, initialPassword: operatorForm.initialPassword }),
      });
      setNotice(result.message);
      setShowCreate(false);
      setOperatorForm({ username: "", email: "", name: "", initialPassword: "", confirmPassword: "" });
      await loadDashboard();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not create the operator.");
    } finally {
      setBusy(false);
    }
  }

  function openResetPassword(operator: Operator) {
    setResetTarget(operator);
    setResetForm({ initialPassword: "", confirmPassword: "" });
    setResetError("");
  }

  function closeResetPassword() {
    if (resetBusy) return;
    setResetTarget(null);
    setResetForm({ initialPassword: "", confirmPassword: "" });
    setResetError("");
  }

  async function resetOperatorPassword(event: FormEvent) {
    event.preventDefault();
    if (!resetTarget || resetBusy) return;
    setResetError("");
    if (resetForm.initialPassword !== resetForm.confirmPassword) {
      setResetError("The initial passwords do not match.");
      return;
    }
    setResetBusy(true);
    try {
      const result = await request<{ message: string }>(
        `/api/admin/operators/${encodeURIComponent(resetTarget.id)}/password`,
        {
          method: "POST",
          body: JSON.stringify({
            initialPassword: resetForm.initialPassword,
            confirmInitialPassword: resetForm.confirmPassword,
          }),
        },
      );
      setNotice(result.message);
      setResetTarget(null);
      setResetForm({ initialPassword: "", confirmPassword: "" });
      await loadDashboard();
    } catch (cause) {
      setResetError(cause instanceof Error ? cause.message : "Could not reset the password.");
    } finally {
      setResetBusy(false);
    }
  }

  async function changeAdminPassword(event: FormEvent) {
    event.preventDefault();
    setError("");
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setError("The new passwords do not match.");
      return;
    }
    setBusy(true);
    try {
      await request("/api/auth/change-password", {
        method: "POST",
        body: JSON.stringify({ currentPassword: passwordForm.currentPassword, newPassword: passwordForm.newPassword }),
      });
      setPasswordForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
      setPasswordChangeRequired(false);
      setNotice("Password changed. You can continue to the dashboard.");
      await loadDashboard();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Password change failed.");
    } finally {
      setBusy(false);
    }
  }

  async function loadDevices(operatorId: string) {
    const result = await request<{ devices: RegisteredDevice[] }>(
      `/api/admin/operators/${encodeURIComponent(operatorId)}/devices`,
    );
    setDevicesByOperator((current) => ({ ...current, [operatorId]: result.devices }));
  }

  async function toggleDevices(operatorId: string) {
    if (expandedOperatorId === operatorId) {
      setExpandedOperatorId(null);
      return;
    }
    setExpandedOperatorId(operatorId);
    setLoadingDevicesFor(operatorId);
    setError("");
    try {
      await loadDevices(operatorId);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not load registered devices.");
    } finally {
      setLoadingDevicesFor(null);
    }
  }

  async function revokeDevice(operatorId: string, device: RegisteredDevice) {
    if (!window.confirm(`Remove ${device.displayName} from this operator? The phone stops syncing and cannot register itself again.`)) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await request(`/api/admin/operators/${encodeURIComponent(operatorId)}/devices`, {
        method: "DELETE",
        body: JSON.stringify({ deviceId: device.id }),
      });
      setNotice(`${device.displayName} was revoked. Authorize it again if the operator should keep using it.`);
      await Promise.all([loadDevices(operatorId), loadDashboard()]);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not remove this device.");
    } finally {
      setBusy(false);
    }
  }

  async function authorizeDevice(operatorId: string, device: RegisteredDevice) {
    if (!window.confirm(`Authorize ${device.displayName} again? Its phone can register and sync after signing in.`)) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await request(`/api/admin/operators/${encodeURIComponent(operatorId)}/devices`, {
        method: "PATCH",
        body: JSON.stringify({ deviceId: device.id }),
      });
      setNotice(`${device.displayName} was authorized again. It can sync after the operator signs in on it.`);
      await Promise.all([loadDevices(operatorId), loadDashboard()]);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not authorize this device.");
    } finally {
      setBusy(false);
    }
  }

  function closeCreateOperator() {
    setShowCreate(false);
    setOperatorForm({ username: "", email: "", name: "", initialPassword: "", confirmPassword: "" });
  }

  async function signOut() {
    await request("/api/auth/logout", { method: "POST" }).catch(() => undefined);
    setAuthenticated(false);
    setPasswordChangeRequired(false);
    setSummary(null);
    setOperators([]);
    setLogin({ identifier: "", password: "" });
  }

  if (checking) return <main className="loading-screen"><span className="brand-mark">C</span><p>Checking secure session…</p></main>;

  if (authenticated && passwordChangeRequired) {
    return (
      <main className="login-shell">
        <section className="login-art"><div className="brand"><span className="brand-mark">C</span><span>casri data amtel</span></div><div className="login-message"><span className="eyebrow">FIRST SIGN-IN</span><h1>Set your own password.</h1><p>Your administrator gave you an initial password. Change it before continuing.</p></div><div className="login-foot">Private administrator access</div></section>
        <section className="login-panel"><form className="login-form" onSubmit={changeAdminPassword}><div><span className="eyebrow">PASSWORD UPDATE REQUIRED</span><h2>Change password</h2><p className="muted">Use at least 10 characters. Neon Managed Better Auth stores the password securely.</p></div><label>Initial password<input type="password" autoComplete="current-password" maxLength={128} value={passwordForm.currentPassword} onChange={(event) => setPasswordForm({ ...passwordForm, currentPassword: event.target.value })} required /></label><label>New password<input type="password" autoComplete="new-password" minLength={10} maxLength={128} value={passwordForm.newPassword} onChange={(event) => setPasswordForm({ ...passwordForm, newPassword: event.target.value })} required /></label><label>Confirm new password<input type="password" autoComplete="new-password" minLength={10} maxLength={128} value={passwordForm.confirmPassword} onChange={(event) => setPasswordForm({ ...passwordForm, confirmPassword: event.target.value })} required /></label>{error && <div className="message error-message" role="alert">{error}</div>}<button className="button primary-button" disabled={busy || passwordForm.newPassword.length < 10}>{busy ? "Updating…" : "Change password"}</button></form></section>
      </main>
    );
  }

  if (!authenticated) {
    return (
      <main className="login-shell">
        <section className="login-art">
          <div className="brand"><span className="brand-mark">C</span><span>casri data amtel</span></div>
          <div className="login-message">
            <span className="eyebrow">OPERATIONS CONSOLE</span>
            <h1>Recharge operations, clearly in view.</h1>
            <p>Manage operator accounts and device access from one secure workspace.</p>
          </div>
          <div className="login-foot"><span className="online-dot" /> Private administrator access</div>
        </section>
        <section className="login-panel">
          <form className="login-form" onSubmit={signIn}>
            <div>
              <span className="eyebrow">WELCOME BACK</span>
              <h2>Sign in to your account</h2>
              <p className="muted">Use your admin username or email.</p>
            </div>
            <label>Username or email<input autoComplete="username" value={login.identifier} onChange={(event) => setLogin({ ...login, identifier: event.target.value })} required placeholder="Enter username or email" /></label>
            <label>Password<input type="password" autoComplete="current-password" value={login.password} onChange={(event) => setLogin({ ...login, password: event.target.value })} required placeholder="Enter password" /></label>
            {error && <div className="message error-message" role="alert">{error}</div>}
            <button className="button primary-button" disabled={busy}>{busy ? "Signing in…" : "Sign in"}<span aria-hidden>↗</span></button>
            <p className="secure-note">Sign-in is protected by Neon Managed Better Auth.</p>
          </form>
        </section>
      </main>
    );
  }

  return (
    <main className="app-shell">
      <aside className="sidebar">
        <div className="brand"><span className="brand-mark">C</span><span>casri data amtel</span></div>
        <div className="workspace-label">WORKSPACE</div>
        <button className="nav-item active"><span>◫</span> Overview</button>
        <button className="nav-item"><span>♙</span> Operators <span className="nav-count">{operators.length}</span></button>
        <div className="sidebar-bottom"><div className="service-card"><span className="online-dot" /><div><strong>Services active</strong><small>Neon database connected</small></div></div><div className="profile"><span className="profile-avatar">{username.slice(0, 1).toUpperCase()}</span><span><strong>{username}</strong><small>Administrator</small></span><button title="Sign out" onClick={signOut}>↪</button></div></div>
      </aside>

      <section className="main-area">
        <header className="topbar"><div><span className="eyebrow">ADMINISTRATION</span><h1>Overview</h1></div><button className="button primary-button compact-button" onClick={() => setShowCreate(true)}>＋ Add operator</button></header>
        <div className="content">
          {notice && <div className="message success-message">{notice}<button onClick={() => setNotice("")}>Dismiss</button></div>}
          {error && <div className="message error-message" role="alert">{error}<button onClick={() => setError("")}>Dismiss</button></div>}
          <section className="welcome-row"><div><span className="eyebrow">MONDAY, {new Intl.DateTimeFormat("en", { month: "long", day: "numeric", year: "numeric" }).format(new Date()).toUpperCase()}</span><h2>Welcome back, {username}</h2><p>Here’s what’s happening with your operator accounts.</p></div><div className="today-badge"><span className="online-dot" /> All systems operational</div></section>

          <section className="stats-grid">
            <article className="stat-card"><div className="stat-top"><span>Total operators</span><span className="stat-icon purple">♙</span></div><strong>{summary?.accounts.total ?? 0}</strong><small>Across all operator accounts</small></article>
            <article className="stat-card"><div className="stat-top"><span>Active accounts</span><span className="stat-icon green">✓</span></div><strong>{summary?.accounts.active ?? 0}</strong><small>Ready to sign in and sync</small></article>
            <article className="stat-card"><div className="stat-top"><span>Connected devices</span><span className="stat-icon blue">▣</span></div><strong>{summary?.activeDevices ?? 0}</strong><small>Across all operator accounts</small></article>
          </section>

          <section className="table-card">
            <div className="table-heading"><div><h3>Operator accounts</h3><p>Accounts invited to use the mobile app</p></div><button className="button secondary-button" onClick={() => setShowCreate(true)}>＋ New operator</button></div>
            {operators.length === 0 ? <div className="empty-state"><span className="empty-icon">♙</span><strong>No operators yet</strong><p>Create the first operator account. They’ll change the initial password at first sign-in.</p><button className="button primary-button" onClick={() => setShowCreate(true)}>Create operator</button></div> : (
              <div className="table-scroll"><table><thead><tr><th>OPERATOR</th><th>STATUS</th><th>DEVICES</th><th>CREATED</th><th /></tr></thead><tbody>{operators.map((operator) => (
                <Fragment key={operator.id}>
                  <tr key={operator.id}>
                    <td><div className="person-cell"><span className="person-avatar">{operator.username.slice(0, 1).toUpperCase()}</span><span><strong>{operator.username}</strong><small>{operator.email}{operator.passwordChangeRequired ? " · password change required" : ""}</small></span></div></td>
                    <td><span className={`status-pill ${operator.status}`}>{operator.status}</span></td>
                    <td>{operator.activeDevices}</td>
                    <td>{new Date(operator.createdAt).toLocaleDateString()}</td>
                    <td><div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}><button className="button secondary-button" onClick={() => void toggleDevices(operator.id)} aria-expanded={expandedOperatorId === operator.id}>{expandedOperatorId === operator.id ? "Hide devices" : "Manage devices"}</button><button className="button secondary-button" onClick={() => openResetPassword(operator)}>Reset password</button></div></td>
                  </tr>
                  {expandedOperatorId === operator.id && (
                    <tr key={`${operator.id}-devices`}>
                      <td colSpan={5}>
                        {loadingDevicesFor === operator.id ? <p>Loading registered devices…</p> : (devicesByOperator[operator.id] ?? []).length === 0 ? <p>No registered devices for this operator.</p> : (
                          <div className="table-scroll"><table><thead><tr><th>DEVICE</th><th>STATUS</th><th>READINESS</th><th>LAST SEEN</th><th /></tr></thead><tbody>
                            {(devicesByOperator[operator.id] ?? []).map((device) => (
                              <tr key={device.id}>
                                <td><strong>{device.displayName}</strong><small>App version {device.appVersion}</small></td>
                                <td><span className={`status-pill ${device.revokedAt ? "suspended" : "active"}`}>{device.revokedAt ? "Revoked" : "Active"}</span></td>
                                <td>
                                  Amtel {device.amtelSendReady ? "ready" : "not ready"} ·
                                  Sahal {device.sahalSmsReady ? "ready" : "not ready"} ·
                                  MyCash {device.mycashSmsReady ? "ready" : "not ready"} ·
                                  EVC {device.evcSmsReady ? "ready" : "not ready"}
                                </td>
                                <td>{device.lastSeenAt ? new Date(device.lastSeenAt).toLocaleString() : "Never"}</td>
                                <td>{device.revokedAt ? <button className="button secondary-button" disabled={busy} onClick={() => void authorizeDevice(operator.id, device)}>Authorize again</button> : <button className="button secondary-button" disabled={busy} onClick={() => void revokeDevice(operator.id, device)}>Remove device</button>}</td>
                              </tr>
                            ))}
                          </tbody></table></div>
                        )}
                      </td>
                    </tr>
                  )}
                </Fragment>
              ))}</tbody></table></div>
            )}
          </section>
          <footer className="footer">casri data amtel <span>•</span> Secure administrator workspace</footer>
        </div>
      </section>

          {resetTarget && <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) closeResetPassword(); }}><form className="modal" onSubmit={resetOperatorPassword}><button className="modal-close" type="button" disabled={resetBusy} onClick={() => closeResetPassword()}>×</button><span className="eyebrow">PASSWORD RECOVERY</span><h2>Reset password</h2><p className="muted">Set a new initial password for <strong>{resetTarget.username}</strong>. Their current password will stop working, and their next sign-in will require choosing a new password.</p><label>New initial password<input type="password" autoComplete="new-password" value={resetForm.initialPassword} onChange={(event) => setResetForm({ ...resetForm, initialPassword: event.target.value })} required minLength={10} maxLength={128} /></label><label>Confirm initial password<input type="password" autoComplete="new-password" value={resetForm.confirmPassword} onChange={(event) => setResetForm({ ...resetForm, confirmPassword: event.target.value })} required minLength={10} maxLength={128} /></label>{resetError && <div className="message error-message" role="alert">{resetError}</div>}<div className="modal-actions"><button className="button secondary-button" type="button" disabled={resetBusy} onClick={() => closeResetPassword()}>Cancel</button><button className="button primary-button" disabled={resetBusy || resetForm.initialPassword.length < 10 || resetForm.initialPassword !== resetForm.confirmPassword}>{resetBusy ? "Resetting…" : "Reset password"}</button></div></form></div>}
          {showCreate && <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) closeCreateOperator(); }}><form className="modal" onSubmit={createOperator}><button className="modal-close" type="button" onClick={() => closeCreateOperator()}>×</button><span className="eyebrow">OPERATOR ACCESS</span><h2>Create operator</h2><p className="muted">Set an initial password and give it to the operator privately. They must change it at first sign-in.</p><label>Username<input autoComplete="off" value={operatorForm.username} onChange={(event) => setOperatorForm({ ...operatorForm, username: event.target.value })} required minLength={3} maxLength={32} /></label><label>Email<input type="email" autoComplete="email" value={operatorForm.email} onChange={(event) => setOperatorForm({ ...operatorForm, email: event.target.value })} required /></label><label>Display name <span className="optional">OPTIONAL</span><input autoComplete="name" value={operatorForm.name} onChange={(event) => setOperatorForm({ ...operatorForm, name: event.target.value })} maxLength={100} /></label><label>Initial password<input type="password" autoComplete="new-password" value={operatorForm.initialPassword} onChange={(event) => setOperatorForm({ ...operatorForm, initialPassword: event.target.value })} required minLength={10} maxLength={128} /></label><label>Confirm initial password<input type="password" autoComplete="new-password" value={operatorForm.confirmPassword} onChange={(event) => setOperatorForm({ ...operatorForm, confirmPassword: event.target.value })} required minLength={10} maxLength={128} /></label>{error && <div className="message error-message">{error}</div>}<div className="modal-actions"><button className="button secondary-button" type="button" onClick={() => closeCreateOperator()}>Cancel</button><button className="button primary-button" disabled={busy || operatorForm.initialPassword.length < 10}>{busy ? "Creating…" : "Create operator"}</button></div></form></div>}
    </main>
  );
}
