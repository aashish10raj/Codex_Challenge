# ADR 0001 · Layered detection

**Status** Accepted for the MVP.

**Context.** BankGuard must recognise structured financial identifiers and distinguish scam advice from questions about scams under a 100 ms added-latency target.

**Decision.** Run bounded normalisation, deterministic rules, and contextual heuristics in both directions. Keep the optional judge interface mock-only and disabled by default. Stronger findings always win.

**Consequences.** Stable rule IDs support repeatable corpus tests and safe explanations. Heuristics can miss unfamiliar wording or flag benign text. Measure recall and false positives separately before changing thresholds. [Detection design](../detection-design.md)
