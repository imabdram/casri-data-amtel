# Prompt 06 — Customer Debt UI

Scope: Compose UI, ViewModel state/actions, and string resources. Work after prompt 03 (reversal semantics) is settled.

Files: `presentation/customers/CustomersScreen.kt` (`CustomerDetailsSheet`), `CustomersViewModel.kt`, `AddEditCustomerForm.kt`, `presentation/components/CustomerCard.kt`, `res/values/strings.xml`.

Acceptance criteria:

- `CustomerDetailsSheet` has a **Debt** button in its existing action grid showing the current debt balance when non-zero.
- Opening Debt shows the balance, the event history (`amount`, `before -> after`, type, note, date), a manual set/adjust field with optional note, and a Reverse action on reversible events with confirmation.
- Manual set/adjust rejects negative, NaN, or infinite values and shows validation feedback.
- `AddEditCustomerForm` lets the operator set the initial/current debt amount; editing an existing customer preserves the balance unless explicitly changed.
- `CustomerCard` shows a quiet debt indicator with the balance when `debtAmount > 0` so debtors are visible without opening the sheet.
- `CustomersViewModel` observes `DebtRepository.observeEvents(selectedCustomerId)`, exposes debt state, and clears it when the sheet closes.
- All labels, errors, and confirmations use `strings.xml` and sentence case; no hardcoded amounts outside the shared money formatter.

Working-tree status: implemented (`CustomersScreen` Edit-first action layout, `CustomerDebtSheet` Add/Pay/Set modes, `AddEditCustomerForm` debt field, `DebtOverviewScreen` search, `strings.xml`); builds and unit tests pass; device visual verification pending.
