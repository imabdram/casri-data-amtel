import { FormEvent } from "react";
import { PasswordForm } from "../admin-types";

type Props = {
  form: PasswordForm;
  onChange: (next: PasswordForm) => void;
  error: string;
  busy: boolean;
  onSubmit: (event: FormEvent) => void;
};

export function PasswordChangeScreen({ form, onChange, error, busy, onSubmit }: Props) {
  return (
    <main className="login-shell">
      <section className="login-art">
        <div className="brand">
          <span className="brand-mark">C</span>
          <span>casri data amtel</span>
        </div>
        <div className="login-message">
          <span className="eyebrow">FIRST SIGN-IN</span>
          <h1>Set your own password.</h1>
          <p>Your administrator gave you an initial password. Change it before continuing.</p>
        </div>
        <div className="login-foot">Private administrator access</div>
      </section>
      <section className="login-panel">
        <form className="login-form" onSubmit={onSubmit}>
          <div>
            <span className="eyebrow">PASSWORD UPDATE REQUIRED</span>
            <h2>Change password</h2>
            <p className="muted">Use at least 10 characters. Neon Managed Better Auth stores the password securely.</p>
          </div>
          <label>
            Initial password
            <input
              type="password"
              autoComplete="current-password"
              maxLength={128}
              value={form.currentPassword}
              onChange={(event) => onChange({ ...form, currentPassword: event.target.value })}
              required
            />
          </label>
          <label>
            New password
            <input
              type="password"
              autoComplete="new-password"
              minLength={10}
              maxLength={128}
              value={form.newPassword}
              onChange={(event) => onChange({ ...form, newPassword: event.target.value })}
              required
            />
          </label>
          <label>
            Confirm new password
            <input
              type="password"
              autoComplete="new-password"
              minLength={10}
              maxLength={128}
              value={form.confirmPassword}
              onChange={(event) => onChange({ ...form, confirmPassword: event.target.value })}
              required
            />
          </label>
          {error && (
            <div className="message error-message" role="alert">
              {error}
            </div>
          )}
          <button className="button primary-button" disabled={busy || form.newPassword.length < 10}>
            {busy ? "Updating…" : "Change password"}
          </button>
        </form>
      </section>
    </main>
  );
}
