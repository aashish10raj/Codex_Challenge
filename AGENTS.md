# BankGuard contributor guide

## Purpose and one-week MVP scope

BankGuard sits between a customer chat UI and an upstream LLM. Screen each input before forwarding it and each output before returning it. Use a mock Example Bank chatbot so the demo runs without provider credentials.

Deliver rule-based checks, heuristics, PII and secret detection, a YAML policy file, a hash-chained audit log, a playground UI, an audit view, a synthetic red-team runner, GitHub Actions CI, and a Docker deployment. Cover prompt injection, jailbreaks, financial-data leakage, and policy violations in both directions. Cut the LLM-judge layer, policy approval workflow, and multi-tenant overrides first if time is short.

## Directory map and commands

| Path | Responsibility |
| --- | --- |
| `backend/` | Spring Boot API, scanners, YAML policy, mock upstream, audit persistence, Flyway migrations |
| `frontend/` | React playground and audit view |
| `docs/` | Seven-day timeline and lifecycle documents for understanding, design, testing, review, shipping, and automation |
| `redteam/corpus/`, `redteam/reports/` | Labelled synthetic scenarios and sanitised evaluation results |
| `evidence/` | Codex Evidence Pack and task log |
| `.github/` | Pull request template and CI workflows |

Planned commands become available as their build files land.

| Working directory | Command | Purpose |
| --- | --- | --- |
| `backend/` | `./mvnw verify` | Run backend tests and verification |
| `frontend/` | `npm test` | Run frontend tests |
| Repository root | `docker compose up` | Start the demo stack |

## Conventions

Group Java packages by responsibility under a common BankGuard base package, including `api`, `screening`, `policy`, `audit`, and `upstream`. Keep HTTP DTOs at the boundary. Use PascalCase for Java types and React components, camelCase for methods, variables, and hooks, and snake_case for SQL names. Use stable rule IDs in policy decisions and tests.

Centralise API error handling. Return a stable error code and request ID. Keep exception details and rejected values out of client responses and logs.

## Data and confidentiality rules

All project data must be synthetic. Use the fictional bank **Example Bank**. Never use real customer records or real Aadhaar, PAN, or card numbers. When a detector requires a realistic format, generate format-valid fakes from synthetic inputs, label fixtures clearly as test data, and use designated test ranges or provider test values where available. Never derive fixtures from customer data.

Exclude employer code and third-party proprietary code. Never commit real credentials. Supply secrets only through environment variables. Keep a credential-free `.env.example` in the repository and local values in ignored files.

Never log raw PII, secrets, or message bodies, including in HTTP tracing, scanner errors, audit events, CI output, and red-team reports. Record only approved metadata such as request ID, direction, decision, and rule IDs. Hash-chain the sanitised audit records.

## Security rules

Validate all inputs, including message length, policy configuration, and pagination. Use parameterised queries only. Apply least privilege to database and service accounts and enforce authorisation on audit access. Fail closed on scanner errors and invalid policy. A failed input scan must prevent the upstream call. A failed output scan must withhold the response.

## Database

Use PostgreSQL 16 only, including for database integration tests. Make schema changes only through versioned Flyway migrations. Never edit an applied migration. Add a new migration for each correction.

## Commit convention

The repository owner commits manually. Use Conventional Commits and keep each commit focused on one change.

## Definition of done

- Relevant tests pass. For a scaffold-only task, verify file contents and record which test commands are pending.
- Update the affected documentation.
- Add a row to `evidence/codex-log.md` with the actual model, effort if known, feature used, and outcome. The owner can fill in the hash after committing.

## Model and reasoning-effort policy

| Effort | Work |
| --- | --- |
| Low | Scaffolding, configuration, documentation |
| Medium | Tests, CI, UI |
| High | Threat modelling, architecture, detection logic, security review, adversarial corpus |

Select a model appropriate to the task and record the reason for the choice. Distinguish planned effort from observed settings. Mark unavailable settings as unknown.

## Code Review Rules

### Review guidelines

For `@codex review`, flag any PII or secret in logs, code, or tests. Check for SQL injection, regex denial of service (ReDoS), missing authorisation checks, and fail-open behaviour in either screening direction. Flag detection changes without tests and any edit to an applied migration.

Flag automation that gives pull-request code access to release or monitoring secrets. Check that every gate reports its measured denominator, and flag changes that silently lower the accepted red-team thresholds.
