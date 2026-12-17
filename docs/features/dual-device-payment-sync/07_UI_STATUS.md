# Prompt 07 — Show clear synchronized status

Read prompts 00–06 and inspect Dashboard, Transactions, Customers, Account/Settings, existing status components, localization resources, and navigation.

Add minimal UI for a synchronized payment event: source device (sanitized label), local/remote status, event time, last sync state, and a clear read-only/no-Amtel explanation where a send action is unavailable. Distinguish “received and parsed,” “synced,” “pending,” “failed,” and “not send-capable.” Do not display raw SMS, PIN, USSD, tokens, or sensitive SIM information.

Keep existing navigation and visual language. Use string resources, loading/error/empty states, accessibility labels, and compact layouts. Add Compose/UI tests for both device capability states, stale/pending sync, duplicate event display, and refresh errors. Update UX documentation and `CHANGELOG.md` for user-visible changes.
