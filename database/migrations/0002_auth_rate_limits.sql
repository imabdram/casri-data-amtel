CREATE TABLE IF NOT EXISTS app.auth_login_attempts (
    id bigserial PRIMARY KEY,
    identifier_fingerprint text NOT NULL,
    ip_fingerprint text NOT NULL,
    attempted_at timestamptz NOT NULL DEFAULT now(),
    succeeded boolean NOT NULL DEFAULT false
);

CREATE INDEX IF NOT EXISTS auth_login_attempts_window_idx
    ON app.auth_login_attempts (identifier_fingerprint, ip_fingerprint, attempted_at DESC);

INSERT INTO app.schema_migrations(version)
VALUES ('0002_auth_rate_limits')
ON CONFLICT (version) DO NOTHING;
