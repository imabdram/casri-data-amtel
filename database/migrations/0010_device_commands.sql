-- Device commands for website-to-phone control.
-- Commands are account-scoped, device-targeted, auditable, and idempotent.
-- No raw SMS, PINs, USSD codes, or SIM IDs.

CREATE TABLE IF NOT EXISTS app.device_commands (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE CASCADE,
    device_id uuid NULL REFERENCES app.devices(id) ON DELETE CASCADE,
    type text NOT NULL,
    payload jsonb NOT NULL DEFAULT '{}'::jsonb,
    status text NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'CLAIMED', 'DONE', 'FAILED', 'EXPIRED', 'CANCELLED')),
    created_by text NOT NULL,
    created_by_username text,
    idempotency_key text NOT NULL,
    expires_at timestamptz NOT NULL,
    claimed_at timestamptz,
    completed_at timestamptz,
    result jsonb,
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (account_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS device_commands_pending_device_idx
    ON app.device_commands (account_id, device_id, created_at)
    WHERE status IN ('PENDING', 'CLAIMED');

CREATE INDEX IF NOT EXISTS device_commands_account_created_idx
    ON app.device_commands (account_id, created_at DESC);

-- Per-account default settings (safe allowlisted keys only).
CREATE TABLE IF NOT EXISTS app.account_settings (
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE CASCADE,
    key text NOT NULL,
    value jsonb NOT NULL,
    updated_by text,
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, key)
);

-- Device-local control preferences. command_target_mode is used by website routing.
CREATE TABLE IF NOT EXISTS app.device_control (
    device_id uuid PRIMARY KEY REFERENCES app.devices(id) ON DELETE CASCADE,
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE CASCADE,
    is_command_target boolean NOT NULL DEFAULT false,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS device_control_account_target_idx
    ON app.device_control (account_id, is_command_target, updated_at DESC);

INSERT INTO app.schema_migrations(version)
VALUES ('0010_device_commands')
ON CONFLICT (version) DO NOTHING;
