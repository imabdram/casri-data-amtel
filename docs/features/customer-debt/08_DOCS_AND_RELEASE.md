# Prompt 08 — Documentation and release gate

Before committing:

- Update `DATABASE.md` (v15, `customers.debtAmount`, `debt_events`, `MIGRATION_14_15`), `DECISIONS.md` (debt model and payment/reversal rules), `IMPLEMENTED_LOGIC.md`, `CHANGELOG.md`, and `TASKS.md` per `AGENTS.md`.
- Confirm only intended files are staged; leave unrelated untracked assets untouched.
- Commit debt feature work only after prompt 07 passes.

Release is a separate step: do not bump versions, sign a release, push, or publish a GitHub release without explicit user approval. When approved, use `dev-tools/scripts/release.ps1` and verify the signed APK before uploading.
