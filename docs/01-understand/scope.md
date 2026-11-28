# One-person, one-week MVP

**Release outcome.** From a clean checkout, a reviewer can start Example Bank with Docker Compose, ask an ordinary banking question, see an unsafe input blocked, and see an unsafe mock reply withheld. An authorised reviewer can inspect the matching audit decisions without seeing either message body.

| Deliver this week | Smallest useful implementation |
| --- | --- |
| Input and output screening | A Spring Boot 3 / Java 21 service with one synchronous chat path. Use bounded rules and heuristics for injection, jailbreaks, PII, secrets, and banking-policy violations. Select rules from validated YAML. Fail closed on errors. |
| Model boundary | One deterministic mock behind an upstream interface. Use fixtures to produce a safe answer or an unsafe synthetic reply. Buffer the whole response before release. |
| Playground and audit | Two React/TypeScript views. Show the customer a safe answer or denial. Restrict audit access and store only decision metadata in hash-chained PostgreSQL 16 records created through Flyway migrations. |
| Verification | One repeatable runner for labelled synthetic cases. Exercise both directions, benign near-misses, failure behaviour, and audit verification. Report the agreed recall, false-positive, and latency measures. |
| Release and evidence | GitHub Actions runs checks. Docker Compose starts the stack without provider credentials. Document startup, recovery, limitations, and the Evidence Pack. A runnable release satisfies the delivery target if hosting slips. |

## Out of scope

Defer the LLM judge, policy approval workflow, and multi-tenant overrides first. Exclude live bank APIs, payments, account lookups, customer onboarding, hosted model integrations, retrieval indexes, and document or email ingestion. Represent indirect injection with pasted synthetic text. Use one Example Bank policy and English-language fixtures, including India-specific terms. Production identity integration, multilingual coverage, and compliance assessment require separate work.

## Time budget and cut line

Spend days 1–2 defining scenarios, policies, and boundaries. On days 3–4, complete one chat path through both scanners and the audit store. Reserve day 5 for corpus tests and review, day 6 for a clean Compose rehearsal, and day 7 for CI and release evidence. If the end-to-end demo fails on day 4, freeze UI polish and extra policy rules. Preserve output withholding, failure tests, audit privacy, and the runnable release. [Seven-day timeline](../00-timeline.md) · [Acceptance metrics](success-metrics.md)
