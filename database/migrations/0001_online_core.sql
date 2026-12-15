-- Core account, device, and synchronization metadata.
-- User credentials remain in Neon Managed Better Auth (neon_auth).
-- Do not add raw SMS, PINs, or Android SIM subscription identifiers here.

CREATE SCHEMA IF NOT EXISTS app;
CREATE EXTENSION IF NOT EXISTS citext;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS app.schema_migrations (
    version text PRIMARY KEY,
    applied_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.admin_users (
    auth_user_id text PRIMARY KEY,
    email citext NOT NULL UNIQUE,
    username citext NOT NULL UNIQUE,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.accounts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    status text NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'suspended', 'closed')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.account_members (
    auth_user_id text PRIMARY KEY,
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE RESTRICT,
    email citext NOT NULL UNIQUE,
    username citext NOT NULL UNIQUE,
    status text NOT NULL DEFAULT 'invited' CHECK (status IN ('invited', 'active', 'suspended')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (account_id, auth_user_id)
);

CREATE TABLE IF NOT EXISTS app.devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE RESTRICT,
    installation_id uuid NOT NULL,
    display_name text NOT NULL,
    app_version text NOT NULL,
    amtelsend_ready boolean NOT NULL DEFAULT false,
    sahal_sms_ready boolean NOT NULL DEFAULT false,
    mycash_sms_ready boolean NOT NULL DEFAULT false,
    evc_sms_ready boolean NOT NULL DEFAULT false,
    last_seen_at timestamptz,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (account_id, installation_id)
);

CREATE INDEX IF NOT EXISTS devices_active_account_idx
    ON app.devices (account_id, created_at)
    WHERE revoked_at IS NULL;

CREATE TABLE IF NOT EXISTS app.sync_events (
    sequence bigserial PRIMARY KEY,
    event_id uuid NOT NULL,
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE RESTRICT,
    device_id uuid REFERENCES app.devices(id) ON DELETE SET NULL,
    entity_type text NOT NULL CHECK (entity_type IN ('customer', 'transaction', 'unknown_payment', 'external_recharge', 'ignored_number')),
    entity_id uuid NOT NULL,
    operation text NOT NULL CHECK (operation IN ('upsert', 'delete')),
    entity_version bigint NOT NULL CHECK (entity_version > 0),
    payload jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (account_id, event_id),
    CHECK ((operation = 'delete' AND payload IS NULL) OR (operation = 'upsert' AND payload IS NOT NULL))
);

CREATE INDEX IF NOT EXISTS sync_events_account_sequence_idx
    ON app.sync_events (account_id, sequence);

CREATE TABLE IF NOT EXISTS app.device_cursors (
    device_id uuid PRIMARY KEY REFERENCES app.devices(id) ON DELETE CASCADE,
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE RESTRICT,
    last_sequence bigint NOT NULL DEFAULT 0 CHECK (last_sequence >= 0),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE OR REPLACE FUNCTION app.enforce_two_active_devices()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    active_count integer;
BEGIN
    -- Serialize registrations for this account so concurrent enrollment cannot exceed two.
    PERFORM 1 FROM app.accounts WHERE id = NEW.account_id FOR UPDATE;

    IF NEW.revoked_at IS NULL THEN
        SELECT count(*) INTO active_count
        FROM app.devices
        WHERE account_id = NEW.account_id
          AND revoked_at IS NULL
          AND id <> NEW.id;

        IF active_count >= 2 THEN
            RAISE EXCEPTION 'account already has two active devices'
                USING ERRCODE = 'check_violation';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS devices_two_active_limit ON app.devices;
CREATE TRIGGER devices_two_active_limit
    BEFORE INSERT OR UPDATE OF account_id, revoked_at ON app.devices
    FOR EACH ROW EXECUTE FUNCTION app.enforce_two_active_devices();

INSERT INTO app.schema_migrations(version)
VALUES ('0001_online_core')
ON CONFLICT (version) DO NOTHING;
