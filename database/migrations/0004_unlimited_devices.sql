-- Device registration is no longer capped at two active devices.
DROP TRIGGER IF EXISTS devices_two_active_limit ON app.devices;
DROP FUNCTION IF EXISTS app.enforce_two_active_devices();

INSERT INTO app.schema_migrations(version)
VALUES ('0004_unlimited_devices')
ON CONFLICT (version) DO NOTHING;
