# Prompt 04 — Pull and apply remote payment events

Read prompts 00–03 and inspect Android sync repositories, Room DAOs, WorkManager workers, authentication state, and transaction screens.

Extend the authenticated client to upload local payment outbox events and pull remote sanitized events using the server cursor. Apply events idempotently to a local read model/history so a remote event is visible without pretending that a local SMS was received. Preserve local transaction ownership and never invoke the SMS parser, USSD queue, or recharge sender for a remote event.

Handle offline mode, token expiry, cursor recovery, partial pages, duplicate events, and malformed server responses safely. Add focused tests for upload acknowledgement, pull/apply, replay, rollback/error handling, and “remote event never sends USSD.” Update Room/schema docs and changelog when needed.
