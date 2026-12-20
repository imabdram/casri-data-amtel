-- The client sends its cursor with every sync request and the server never reads the
-- stored value, so the per-device cursor table only added writes and migration weight.
DROP TABLE IF EXISTS app.device_cursors;
