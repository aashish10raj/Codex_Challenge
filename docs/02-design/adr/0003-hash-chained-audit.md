# ADR 0003 · Hash-chain sanitised audit events

**Status** Accepted for the MVP.

**Context.** Reviewers need to detect missing or altered decisions without retaining synthetic conversations or sensitive identifiers.

**Decision.** Serialise metadata-only appends through one locked PostgreSQL head row. Bind every event to its predecessor with SHA-256 and a versioned canonical representation. Verify a consistent snapshot including its head.

**Consequences.** Concurrent requests share an ordered history. The single writer lock limits throughput, so measure contention in the latency run. Someone with full database control can rewrite the entire chain. Stronger evidence would require a separately protected checkpoint. [Data model](../data-model.md)
