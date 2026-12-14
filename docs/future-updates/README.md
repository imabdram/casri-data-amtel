# Future updates — start here

Use [00_IMPLEMENTATION_ORDER.md](00_IMPLEMENTATION_ORDER.md) as the single roadmap. The numbered topic folders follow implementation order; each topic's plan files begin with `00_`, `01_`, and so on. Work on one numbered item at a time and open only the linked plan for that item. Do not give an implementation agent every document in this folder; that wastes context and mixes unrelated features.

These documents describe future work unless a plan explicitly marks parts as already implemented. Check that status before assigning a task; do not implement completed items again.

## Fixed project boundaries

- Core SMS, customer matching, local data, and SIM/USSD workflows remain usable offline.
- Keep Neon credentials out of the app and browser; access the database through an authenticated backend.
- Ordinary data sync never triggers USSD. Only a request from the authenticated Casri management website/backend may enter the phone's recharge queue; the phone validates and locally confirms it.
- Never use real payment/recharge transactions in automated tests.

## Roadmap

See [ordered implementation plan](00_IMPLEMENTATION_ORDER.md).

For the online account/database/website sequence only, see [online sync and website order](00_ONLINE_SYNC_WEBSITE_ORDER.md).
