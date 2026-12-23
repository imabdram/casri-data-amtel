"use client";

import { FormEvent, Fragment, useCallback, useEffect, useState } from "react";
import {
  LoginForm,
  Operator,
  OperatorForm,
  PasswordForm,
  RegisteredDevice,
  ResetForm,
  Summary,
} from "./admin-types";
import { RequestError, request } from "./http";
import { CreateOperatorModal } from "./components/CreateOperatorModal";
import { PasswordChangeScreen } from "./components/PasswordChangeScreen";
import { ResetPasswordModal } from "./components/ResetPasswordModal";
import { SignInScreen } from "./components/SignInScreen";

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
  const [resetForm, setResetForm] = useState<ResetForm>({ initialPassword: "", confirmPassword: "" });
  const [resetBusy, setResetBusy] = useState(false);
  const [resetError, setResetError] = useState("");
  const [summary, setSummary] = useState<Summary | null>(null);
  const [showCreate, setShowCreate] = useState(false);
  const [login, setLogin] = useState<LoginForm>({ identifier: "", password: "" });
  const [operatorForm, setOperatorForm] = useState<OperatorForm>({
    username: "",
    email: "",
    name: "",
    initialPassword: "",
    confirmPassword: "",
  });
  const [passwordForm, setPasswordForm] = useState<PasswordForm>({
    currentPassword: "",
    newPassword: "",
    confirmPassword: "",
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const loadDashboard = useCallback(async () => {
    const session = await request<{
      authenticated: boolean;
      username: string;
      passwordChangeRequired: boolean;
    }>("/api/auth/session");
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
  }, []);

  useEffect(() => {
    let active = true;
    void (async () => {
      try {
        await loadDashboard();
      } catch (cause) {
        if (!active) return;
        // Only an actual 401 means signed out. A 500 or a timeout must not look like one.
        if (cause instanceof RequestError && cause.status === 401) {
          setAuthenticated(false);
        } else {
          setError(cause instanceof Error ? cause.message : "Could not load the dashboard.");
        }
      } finally {
        if (active) setChecking(false);
      }
    })();
    return () => {
      active = false;
    };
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
        body: JSON.stringify({
          username: operatorForm.username,
          email: operatorForm.email,
          name: operatorForm.name,
          initialPassword: operatorForm.initialPassword,
        }),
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
        body: JSON.stringify({
          currentPassword: passwordForm.currentPassword,
          newPassword: passwordForm.newPassword,
        }),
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

  if (checking) {
    return (
      <main className="loading-screen">
        <span className="brand-mark">C</span>
        <p>Checking secure session…</p>
      </main>
    );
  }

  if (authenticated && passwordChangeRequired) {
    return (
      <PasswordChangeScreen
        form={passwordForm}
        onChange={setPasswordForm}
        error={error}
        busy={busy}
        onSubmit={changeAdminPassword}
      />
    );
  }

  if (!authenticated) {
    return (
      <SignInScreen
        login={login}
        onChange={setLogin}
        error={error}
        busy={busy}
        onSubmit={signIn}
      />
    );
  }

  const todayLabel = new Intl.DateTimeFormat("en", {
    weekday: "long",
    month: "long",
    day: "numeric",
    year: "numeric",
  })
    .format(new Date())
    .toUpperCase();

  return (
    <main className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">C</span>
          <span>casri data amtel</span>
        </div>
        <div className="workspace-label">WORKSPACE</div>
        <button className="nav-item active">
          <span>◫</span> Overview
        </button>
        <button className="nav-item">
          <span>♙</span> Operators <span className="nav-count">{operators.length}</span>
        </button>
        <div className="sidebar-bottom">
          <div className="service-card">
            <span className="online-dot" />
            <div>
              <strong>Services active</strong>
              <small>Neon database connected</small>
            </div>
          </div>
          <div className="profile">
            <span className="profile-avatar">{username.slice(0, 1).toUpperCase()}</span>
            <span>
              <strong>{username}</strong>
              <small>Administrator</small>
            </span>
            <button title="Sign out" onClick={signOut}>
              ↪
            </button>
          </div>
        </div>
      </aside>

      <section className="main-area">
        <header className="topbar">
          <div>
            <span className="eyebrow">ADMINISTRATION</span>
            <h1>Overview</h1>
          </div>
          <button className="button primary-button compact-button" onClick={() => setShowCreate(true)}>
            ＋ Add operator
          </button>
        </header>
        <div className="content">
          {notice && (
            <div className="message success-message">
              {notice}
              <button onClick={() => setNotice("")}>Dismiss</button>
            </div>
          )}
          {error && (
            <div className="message error-message" role="alert">
              {error}
              <button onClick={() => setError("")}>Dismiss</button>
            </div>
          )}

          <section className="welcome-row">
            <div>
              <span className="eyebrow">{todayLabel}</span>
              <h2>Welcome back, {username}</h2>
              <p>Here’s what’s happening with your operator accounts.</p>
            </div>
            <div className="today-badge">
              <span className="online-dot" /> All systems operational
            </div>
          </section>

          <section className="stats-grid">
            <article className="stat-card">
              <div className="stat-top">
                <span>Total operators</span>
                <span className="stat-icon purple">♙</span>
              </div>
              <strong>{summary?.accounts.total ?? 0}</strong>
              <small>Across all operator accounts</small>
            </article>
            <article className="stat-card">
              <div className="stat-top">
                <span>Active accounts</span>
                <span className="stat-icon green">✓</span>
              </div>
              <strong>{summary?.accounts.active ?? 0}</strong>
              <small>Ready to sign in and sync</small>
            </article>
            <article className="stat-card">
              <div className="stat-top">
                <span>Connected devices</span>
                <span className="stat-icon blue">▣</span>
              </div>
              <strong>{summary?.activeDevices ?? 0}</strong>
              <small>Across all operator accounts</small>
            </article>
          </section>

          <section className="table-card">
            <div className="table-heading">
              <div>
                <h3>Operator accounts</h3>
                <p>Accounts invited to use the mobile app</p>
              </div>
              <button className="button secondary-button" onClick={() => setShowCreate(true)}>
                ＋ New operator
              </button>
            </div>
            {operators.length === 0 ? (
              <div className="empty-state">
                <span className="empty-icon">♙</span>
                <strong>No operators yet</strong>
                <p>Create the first operator account. They’ll change the initial password at first sign-in.</p>
                <button className="button primary-button" onClick={() => setShowCreate(true)}>
                  Create operator
                </button>
              </div>
            ) : (
              <div className="table-scroll">
                <table>
                  <thead>
                    <tr>
                      <th>OPERATOR</th>
                      <th>STATUS</th>
                      <th>DEVICES</th>
                      <th>CREATED</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {operators.map((operator) => (
                      <Fragment key={operator.id}>
                        <tr>
                          <td>
                            <div className="person-cell">
                              <span className="person-avatar">
                                {operator.username.slice(0, 1).toUpperCase()}
                              </span>
                              <span>
                                <strong>{operator.username}</strong>
                                <small>{operator.email}</small>
                                <small>
                                  Joined {new Date(operator.createdAt).toLocaleDateString()} ·{" "}
                                  {operator.activeDevices}{" "}
                                  {operator.activeDevices === 1 ? "device" : "devices"}
                                </small>
                                <small className={operator.passwordChangeRequired ? "operator-flag" : undefined}>
                                  {operator.passwordChangeRequired
                                    ? "Password change required"
                                    : "Password set"}
                                </small>
                                <small className="operator-meta">
                                  Account {operator.accountId.slice(0, 8)} · User{" "}
                                  {operator.id.slice(0, 8)}
                                </small>
                              </span>
                            </div>
                          </td>
                          <td>
                            <span className={`status-pill ${operator.status}`}>{operator.status}</span>
                          </td>
                          <td>{operator.activeDevices}</td>
                          <td>{new Date(operator.createdAt).toLocaleDateString()}</td>
                          <td>
                            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
                              <button
                                className="button secondary-button"
                                onClick={() => void toggleDevices(operator.id)}
                                aria-expanded={expandedOperatorId === operator.id}
                              >
                                {expandedOperatorId === operator.id ? "Hide devices" : "Manage devices"}
                              </button>
                              <button className="button secondary-button" onClick={() => openResetPassword(operator)}>
                                Reset password
                              </button>
                            </div>
                          </td>
                        </tr>
                        {expandedOperatorId === operator.id && (
                          <tr>
                            <td colSpan={5}>
                              {loadingDevicesFor === operator.id ? (
                                <p>Loading registered devices…</p>
                              ) : (devicesByOperator[operator.id] ?? []).length === 0 ? (
                                <p>No registered devices for this operator.</p>
                              ) : (
                                <div className="table-scroll">
                                  <table>
                                    <thead>
                                      <tr>
                                        <th>DEVICE</th>
                                        <th>STATUS</th>
                                        <th>READINESS</th>
                                        <th>LAST SEEN</th>
                                        <th />
                                      </tr>
                                    </thead>
                                    <tbody>
                                      {(devicesByOperator[operator.id] ?? []).map((device) => (
                                        <tr key={device.id}>
                                          <td>
                                            <strong>{device.displayName}</strong>
                                            <small>App version {device.appVersion}</small>
                                          </td>
                                          <td>
                                            <span className={`status-pill ${device.revokedAt ? "suspended" : "active"}`}>
                                              {device.revokedAt ? "Revoked" : "Active"}
                                            </span>
                                          </td>
                                          <td>
                                            Amtel {device.amtelSendReady ? "ready" : "not ready"} ·
                                            Sahal {device.sahalSmsReady ? "ready" : "not ready"} ·
                                            MyCash {device.mycashSmsReady ? "ready" : "not ready"} ·
                                            EVC {device.evcSmsReady ? "ready" : "not ready"}
                                          </td>
                                          <td>
                                            {device.lastSeenAt
                                              ? new Date(device.lastSeenAt).toLocaleString()
                                              : "Never"}
                                          </td>
                                          <td>
                                            {device.revokedAt ? (
                                              <button
                                                className="button secondary-button"
                                                disabled={busy}
                                                onClick={() => void authorizeDevice(operator.id, device)}
                                              >
                                                Authorize again
                                              </button>
                                            ) : (
                                              <button
                                                className="button secondary-button"
                                                disabled={busy}
                                                onClick={() => void revokeDevice(operator.id, device)}
                                              >
                                                Remove device
                                              </button>
                                            )}
                                          </td>
                                        </tr>
                                      ))}
                                    </tbody>
                                  </table>
                                </div>
                              )}
                            </td>
                          </tr>
                        )}
                      </Fragment>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
          <footer className="footer">
            casri data amtel <span>•</span> Secure administrator workspace
          </footer>
        </div>
      </section>

      {resetTarget && (
        <ResetPasswordModal
          target={resetTarget}
          form={resetForm}
          onChange={setResetForm}
          error={resetError}
          busy={resetBusy}
          onClose={closeResetPassword}
          onSubmit={resetOperatorPassword}
        />
      )}
      {showCreate && (
        <CreateOperatorModal
          form={operatorForm}
          onChange={setOperatorForm}
          error={error}
          busy={busy}
          onClose={closeCreateOperator}
          onSubmit={createOperator}
        />
      )}
    </main>
  );
}
