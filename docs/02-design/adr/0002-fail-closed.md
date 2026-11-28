# ADR 0002 · Fail closed at both release boundaries

**Status** Accepted for the MVP.

**Context.** Even one streamed token can disclose an identifier before a final screening decision. An asynchronous audit write can lose the record explaining a release.

**Decision.** Commit the input decision before calling the adapter. Buffer its full reply and commit the output decision before release. Withhold on policy, scan, redaction, or audit failure. Use a stable service error distinct from a policy denial.

**Consequences.** A database outage interrupts chat. Test input failures using the adapter call count and output failures using the bytes delivered to the client. Recovery resumes only with valid policy and healthy dependencies. [Architecture](../architecture.md)
