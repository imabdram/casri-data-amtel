-- Sign-in cleanup deletes old attempts by attempted_at, but the only index starts
-- with the identifier and IP fingerprints, so the delete had to scan the table.
CREATE INDEX IF NOT EXISTS auth_login_attempts_attempted_at_idx
    ON app.auth_login_attempts (attempted_at);

INSERT INTO app.schema_migrations(version)
VALUES ('0009_auth_login_attempts_attempted_at')
ON CONFLICT (version) DO NOTHING;
