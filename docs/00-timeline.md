# BankGuard seven-day MVP plan

| Day | Lifecycle stage | Deliverable and completion check |
| --- | --- | --- |
| 1 · Nov 28 | 01 Understand | Agree on the Example Bank demo, synthetic data rules, and acceptance scenarios for allowed chat, blocked input, and withheld output. Record scope and evidence. |
| 2 · Nov 29 | 02 Design | Trace both screening paths and trust boundaries. Define YAML policy, API decisions, audit metadata, hash-chain verification, and failure behaviour. |
| 3 · Nov 30 | 03 Build | Wire the mock upstream to input and output scanners. Exercise allow, block, and scanner-error decisions against a small YAML policy. |
| 4 · Dec 1 | 03 Build and 04 Test | Connect the playground and audit view. Persist sanitised hash-chained events with Flyway and PostgreSQL. Test redaction, concurrent appends, tamper detection, and output withholding. |
| 5 · Dec 2 | 04 Test and 05 Review | Run labelled synthetic cases in both directions with the red-team runner. Review false positives, scanner failures, log privacy, regex bounds, and audit access. Fix release blockers. |
| 6 · Dec 3 | 06 Ship and 07 Operate | Bring up a clean Docker Compose deployment, run a demo chat, verify audit integrity, and document startup, health checks, recovery, and shutdown. Capture release evidence. |
| 7 · Dec 4 | 08 Automate | Run backend, frontend, and synthetic regression checks in GitHub Actions. Rehearse the documented release, collect results, and finish the Evidence Pack. |

## Cut line

Keep the LLM-judge layer, policy approval workflow, and multi-tenant overrides outside the seven-day release. At the end of day 4, if the playground cannot demonstrate an allowed exchange and a blocked exchange with sanitised audit records, freeze UI polish and extra policy rules. Prioritise both screening paths, regression tests, and a repeatable Docker release. A clean Compose run is the submission fallback if hosted deployment slips.
