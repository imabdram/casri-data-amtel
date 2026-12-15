-- First-login password change is enforced by the app; password hashes stay in
-- Neon Managed Better Auth's credential tables.
ALTER TABLE app.admin_users
    ADD COLUMN IF NOT EXISTS password_change_required boolean NOT NULL DEFAULT false;

ALTER TABLE app.account_members
    ADD COLUMN IF NOT EXISTS password_change_required boolean NOT NULL DEFAULT false;

INSERT INTO app.schema_migrations(version)
VALUES ('0003_password_change_required')
ON CONFLICT (version) DO NOTHING;
