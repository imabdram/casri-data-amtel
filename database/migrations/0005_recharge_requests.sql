-- Phone-to-phone recharge requests.
--
-- The server stores only routing and lifecycle state. The target phone loads the
-- referenced transaction from its own local database, validates it, and only then
-- queues USSD through the existing safeguards. The server never executes USSD and
-- stores no phone numbers, SMS content, PINs, or USSD strings.

CREATE TABLE IF NOT EXISTS app.recharge_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid NOT NULL REFERENCES app.accounts(id) ON DELETE CASCADE,
    requested_by_device_id uuid NOT NULL REFERENCES app.devices(id) ON DELETE CASCADE,
    target_device_id uuid NOT NULL REFERENCES app.devices(id) ON DELETE CASCADE,
    transaction_sync_id uuid NOT NULL,
    -- Local updatedAt of the transaction when the request was created. The target waits
    -- until its synced copy is at least this new before validating the status.
    expected_updated_at bigint NOT NULL DEFAULT 0,
    status text NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'CLAIMED', 'ACCEPTED', 'REJECTED', 'EXPIRED', 'CANCELLED')),
    message text,
    idempotency_key text NOT NULL,
    expires_at timestamptz NOT NULL,
    claimed_at timestamptz,
    completed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (account_id, idempotency_key)
);

-- Pending-work lookup for the target phone.
CREATE INDEX IF NOT EXISTS recharge_requests_target_idx
    ON app.recharge_requests (target_device_id, status, created_at);

-- One open request per transaction: a retry cannot be dispatched twice.
CREATE UNIQUE INDEX IF NOT EXISTS recharge_requests_one_open_per_transaction
    ON app.recharge_requests (account_id, transaction_sync_id)
    WHERE status IN ('PENDING', 'CLAIMED');

INSERT INTO app.schema_migrations(version)
VALUES ('0005_recharge_requests')
ON CONFLICT (version) DO NOTHING;
