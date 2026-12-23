import { FormEvent } from "react";
import { LoginForm } from "../admin-types";

type Props = {
  login: LoginForm;
  onChange: (next: LoginForm) => void;
  error: string;
  busy: boolean;
  onSubmit: (event: FormEvent) => void;
};

export function SignInScreen({ login, onChange, error, busy, onSubmit }: Props) {
  return (
    <main className="login-shell">
      <section className="login-art">
        <div className="brand">
          <span className="brand-mark">C</span>
          <span>casri data amtel</span>
        </div>
        <div className="login-message">
          <span className="eyebrow">OPERATIONS CONSOLE</span>
          <h1>Recharge operations, clearly in view.</h1>
          <p>Manage operator accounts and device access from one secure workspace.</p>
        </div>
        <div className="login-foot">
          <span className="online-dot" /> Private administrator access
        </div>
      </section>
      <section className="login-panel">
        <form className="login-form" onSubmit={onSubmit}>
          <div>
            <span className="eyebrow">WELCOME BACK</span>
            <h2>Sign in to your account</h2>
            <p className="muted">Use your admin username or email.</p>
          </div>
          <label>
            Username or email
            <input
              autoComplete="username"
              value={login.identifier}
              onChange={(event) => onChange({ ...login, identifier: event.target.value })}
              required
              placeholder="Enter username or email"
            />
          </label>
          <label>
            Password
            <input
              type="password"
              autoComplete="current-password"
              value={login.password}
              onChange={(event) => onChange({ ...login, password: event.target.value })}
              required
              placeholder="Enter password"
            />
          </label>
          {error && (
            <div className="message error-message" role="alert">
              {error}
            </div>
          )}
          <button className="button primary-button" disabled={busy}>
            {busy ? "Signing in…" : "Sign in"}
            <span aria-hidden>↗</span>
          </button>
          <p className="secure-note">Sign-in is protected by Neon Managed Better Auth.</p>
        </form>
      </section>
    </main>
  );
}
