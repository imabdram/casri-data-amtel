-- Allow the Amtel sale/reversal read model in the shared sync event log.
-- Android has recorded these events in its outbox since the dual-phone sync work;
-- the original entity-type check only listed the five earlier entity types.

ALTER TABLE app.sync_events DROP CONSTRAINT IF EXISTS sync_events_entity_type_check;

ALTER TABLE app.sync_events ADD CONSTRAINT sync_events_entity_type_check
    CHECK (entity_type IN (
        'customer',
        'transaction',
        'unknown_payment',
        'external_recharge',
        'ignored_number',
        'amtel_sales_event'
    ));

INSERT INTO app.schema_migrations(version)
VALUES ('0006_amtel_sales_sync_events')
ON CONFLICT (version) DO NOTHING;
