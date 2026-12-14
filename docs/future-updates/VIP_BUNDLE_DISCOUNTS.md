# VIP bundle discounts

Status: **Future planning — no discount behavior is implemented**

## Goal

Allow an operator to give selected customers a discounted payment amount while still delivering the intended full bundle. For example, a customer assigned a VIP discount could pay **0.45** and receive the **0.5** bundle.

The discount changes the payment amount accepted for a bundle; it must not silently change the bundle's USSD code or cause the app to send a different recharge amount than the operator expects.

## Product rules to decide

- Decide whether VIP status is a customer setting, a customer group, or a time-limited promotion.
- Allow an authorized operator to set the discounted amount per bundle and customer/group.
- Define whether a discount is a fixed price or percentage, and how rounding works for currency amounts.
- Define start/end dates, usage limits, and whether discounts can be combined.
- Decide how discounts apply when one payment number belongs to multiple customers or an unknown payment needs review.
- Keep the standard bundle price visible alongside the discounted price.
- Record which discount rule matched each payment so the decision can be reviewed later.

## Safety and accounting requirements

- Match payment amount against the explicitly configured discounted price with a defined tolerance; do not infer discounts from approximate amounts.
- Show the customer, received amount, standard bundle price, discount, and resulting bundle before any manually initiated recharge.
- Preserve the actual received amount and the bundle delivered as separate transaction facts.
- Never let remote sync or a discount configuration alone trigger USSD; use the existing recharge confirmation and safeguards.
- Prevent duplicate payments or retries from applying a discount twice.
- Provide a way to disable a discount and keep an audit trail of changes.

## Implementation outline for a later version

1. Approve pricing, permissions, validity, rounding, and matching rules.
2. Update `REQUIREMENTS.md` and decide whether the Room schema needs discount/group entities and an explicit migration.
3. Add domain validation and simulated unit tests for exact prices, boundaries, expiry, and duplicate payment handling.
4. Add customer or group controls and show the standard and discounted price clearly in the UI.
5. Verify payment matching and recharge confirmation with simulated data; never use a real transaction for tests.
6. If cloud sync is later enabled, define account ownership and conflict handling for discount rules before synchronizing them.

Do not begin implementation until pricing behavior and authorization to create or change discounts are approved.
