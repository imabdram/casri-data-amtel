import { FormEvent } from "react";
import { Operator, ResetForm } from "../admin-types";

type Props = {
  target: Operator;
  form: ResetForm;
  onChange: (next: ResetForm) => void;
  error: string;
  busy: boolean;
  onClose: () => void;
  onSubmit: (event: FormEvent) => void;
};

export function ResetPasswordModal({ target, form, onChange, error, busy, onClose, onSubmit }: Props) {
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <form className="modal" onSubmit={onSubmit}>
        <button className="modal-close" type="button" disabled={busy} onClick={onClose}>
          ×
        </button>
        <span className="eyebrow">PASSWORD RECOVERY</span>
        <h2>Reset password</h2>
        <p className="muted">
          Set a new initial password for <strong>{target.username}</strong>. Their current password
          will stop working, and their next sign-in will require choosing a new password.
        </p>
        <label>
          New initial password
          <input
            type="password"
            autoComplete="new-password"
            value={form.initialPassword}
            onChange={(event) => onChange({ ...form, initialPassword: event.target.value })}
            required
            minLength={10}
            maxLength={128}
          />
        </label>
        <label>
          Confirm initial password
          <input
            type="password"
            autoComplete="new-password"
            value={form.confirmPassword}
            onChange={(event) => onChange({ ...form, confirmPassword: event.target.value })}
            required
            minLength={10}
            maxLength={128}
          />
        </label>
        {error && (
          <div className="message error-message" role="alert">
            {error}
          </div>
        )}
        <div className="modal-actions">
          <button className="button secondary-button" type="button" disabled={busy} onClick={onClose}>
            Cancel
          </button>
          <button
            className="button primary-button"
            disabled={busy || form.initialPassword.length < 10 || form.initialPassword !== form.confirmPassword}
          >
            {busy ? "Resetting…" : "Reset password"}
          </button>
        </div>
      </form>
    </div>
  );
}
