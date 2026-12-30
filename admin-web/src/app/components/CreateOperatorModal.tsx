import { FormEvent } from "react";
import { OperatorForm } from "../admin-types";

type Props = {
  form: OperatorForm;
  onChange: (next: OperatorForm) => void;
  error: string;
  busy: boolean;
  onClose: () => void;
  onSubmit: (event: FormEvent) => void;
};

export function CreateOperatorModal({ form, onChange, error, busy, onClose, onSubmit }: Props) {
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <form className="modal" onSubmit={onSubmit}>
        <button className="modal-close" type="button" onClick={onClose}>
          ×
        </button>
        <span className="eyebrow">OPERATOR ACCESS</span>
        <h2>Create operator</h2>
        <p className="muted">
          Set an initial password and give it to the operator privately. They must change it at
          first sign-in.
        </p>
        <label>
          Username
          <input
            autoComplete="off"
            value={form.username}
            onChange={(event) => onChange({ ...form, username: event.target.value })}
            required
            pattern="[a-zA-Z0-9._-]{3,32}"
            title="Use 3–32 letters, numbers, dots, underscores, or hyphens."
            minLength={3}
            maxLength={32}
          />
        </label>
        <label>
          Email
          <input
            type="email"
            autoComplete="email"
            value={form.email}
            onChange={(event) => onChange({ ...form, email: event.target.value })}
            required
          />
        </label>
        <label>
          Display name <span className="optional">OPTIONAL</span>
          <input
            autoComplete="name"
            value={form.name}
            onChange={(event) => onChange({ ...form, name: event.target.value })}
            maxLength={100}
          />
        </label>
        <label>
          Initial password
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
        {error && <div className="message error-message">{error}</div>}
        <div className="modal-actions">
          <button className="button secondary-button" type="button" onClick={onClose}>
            Cancel
          </button>
          <button
            className="button primary-button"
            disabled={busy || form.initialPassword.length < 10}
          >
            {busy ? "Creating…" : "Create operator"}
          </button>
        </div>
      </form>
    </div>
  );
}
