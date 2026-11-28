# Architecture

One Spring Boot service owns both screening boundaries. The React playground sends a single message to the synchronous proxy. The admin UI reads decision metadata using a separate reviewer role. Only the proxy calls the deterministic Example Bank adapter. Direct screening endpoints evaluate one boundary without invoking the adapter.

```mermaid
flowchart LR
  UI[Playground] --> API[Screening API]
  Admin[Admin UI] -->|reviewer token| API
  API --> I[Input scanner]
  API --> O[Output scanner]
  I --> P[Policy engine]
  O --> P
  P -->|REDACT| R[PII redactor]
  API --> U[Mock upstream chatbot adapter]
  API --> A[Audit logger]
  A --> DB[(PostgreSQL)]
  API -->|authorised metadata reads| DB
```

```mermaid
sequenceDiagram
  participant C as Customer
  participant G as Screening API
  participant S as Scanner and policy
  participant A as Audit logger
  participant M as Mock adapter
  C->>G: Submit one message
  G->>S: Evaluate input under pinned policy
  S-->>G: Decision and permitted content if any
  G->>A: Commit input decision
  alt Input blocked
    G-->>C: Safe denial
  else Input permitted and audit committed
    G->>M: Forward permitted input
    M-->>G: Complete buffered reply
    G->>S: Evaluate output under same policy
    S-->>G: Decision and permitted content if any
    G->>A: Commit output decision
    alt Output blocked
      G-->>C: Safe denial
    else Output permitted and audit committed
      G-->>C: Release permitted reply as plain text
    end
  end
```

**Release gates.** Validate the body and take one immutable policy snapshot at ingress. A WARN permits content with a fixed notice. REDACT permits only a verified replacement. BLOCK returns a body-free policy denial (no submitted or upstream text). Never stream model tokens. A scanner, redactor, policy, or audit failure stops the path with 503 and a safe error code. An invalid startup policy keeps the service unready. An upstream failure yields 502. No fallback calls or raw-body telemetry. A committed input event can legitimately exist without an output event.

**Latency budget.** Allocate 20 ms to each direction’s scan, policy and redaction, 20 ms to each durable append, and 20 ms to validation, buffering, and response construction combined. These allocations guide tuning. Measure the actual end-to-end p95 against 100 ms excluding mock wait. Bound input and buffered output to 8 KiB UTF-8 each, with a separate 32 KiB HTTP envelope cap. Reject oversized client data before scanning and withhold oversized upstream replies. [Measurement protocol](../01-understand/success-metrics.md)

**Access.** Login exchanges environment-provisioned demo credentials for 15-minute signed JWTs for ADMIN and ANALYST. Assign the role on the server. Both human roles can use chat and read audit data, integrity results, stats, and policy summaries. Direct screening requires a separate SERVICE API key in the X-API-Key header. Keep tokens out of URLs, logs, and browser persistence. Use TLS on a hosted deployment and rate-limit login and expensive reads.
