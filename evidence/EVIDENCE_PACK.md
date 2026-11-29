# BankGuard Codex Evidence Pack

This index ties build requests to repository artifacts and checks. Use the [Codex log](codex-log.md) for individual task records. The owner commits manually. The log currently contains no commit hashes or verified hand-edited changes, so those fields are marked **not recorded**. PR feedback supplied by the owner is identified separately from manual edits.

## Lifecycle record

| Stage | What I asked Codex | Model, effort and reason | What Codex produced | My corrections by hand | Commit hashes in log |
| --- | --- | --- | --- | --- | --- |
| 01 Understand | Inspect and scaffold the existing checkout. Define the problem, threat model, regulatory boundaries, metrics and solo MVP scope. | GPT-6 (Codex), effort unknown. Local editing and source checking supported both scaffold work and threat analysis. | [Project instructions](../AGENTS.md), [timeline](../docs/00-timeline.md), [problem brief](../docs/01-understand/problem-brief.md), [threat model](../docs/01-understand/threat-model.md), [regulatory context](../docs/01-understand/regulatory-context.md), and [acceptance targets](../docs/01-understand/success-metrics.md). | Not recorded | Not recorded |
| 02 Design | Specify synchronous screening, detection layers, YAML policy, API, and audit chain before implementation. | GPT-6 (Codex), effort unknown. Architecture work called for reasoning across API, trust and persistence boundaries. | [Architecture](../docs/02-design/architecture.md), [OpenAPI contract](../docs/02-design/api-spec.yaml), [policy schema](../docs/02-design/policy-schema.md), [data model](../docs/02-design/data-model.md), and [architecture decisions](../docs/02-design/adr). | Not recorded | Not recorded |
| 03 Build | Implement the backend foundation, detection, tamper-evident audit, mock chatbot, and React UI in separate steps. | GPT-6 (Codex) for backend foundation, detection and audit. GPT-6.2 Sol (Codex) for the UI. Effort unknown for both. Backend work called for coordination across security, database and screening paths. UI work needed typed request wiring and interaction tests. | [Backend](../backend/src), [Playground](../frontend/src/Playground.tsx), [Analyst Console](../frontend/src/AnalystConsole.tsx), and [Dashboard](../frontend/src/Dashboard.tsx). | Not recorded | Not recorded |
| 04 Test | Build a synthetic evaluation corpus and runner. Add detection properties, integration coverage and an end-to-end analyst flow. | GPT-6.2 Sol (Codex), effort unknown. The work combined fixture design, reproducible scoring and live browser verification. | [Corpus](../redteam/corpus/example-bank.jsonl), [runner](../redteam/run.py), [saved report](../redteam/reports/stage-5/before.md), [browser test](../frontend/e2e/analyst.spec.ts), and [known limitations](../docs/04-test/known-limitations.md). | Not recorded | Not recorded |
| 05 Review | Review and harden against the threat model, scan dependencies and source, and rerun the same corpus. I supplied PR review feedback on card detection and benign warning scoring. | GPT-6 (Codex) on the card review fix and GPT-6.2 Sol (Codex) on the broader hardening and scoring fix. Effort unknown for both. Security review needed code and runtime evidence, followed by targeted regressions. | [Security review](../docs/05-review/security-review.md), [before/after comparison](../redteam/reports/stage-5/comparison.md), [card regression](../backend/src/test/java/com/examplebank/bankguard/detection/DetectionTest.java), and [scoring regression](../redteam/test_run.py). | No manual edits recorded. Codex implemented both supplied review fixes. | Not recorded |
| 06 Ship | Package the Compose release, secure the production profile, seed synthetic data, and prepare a public deployment. | GPT-6.2 Sol (Codex), effort unknown. Container wiring was checked against a fresh PostgreSQL volume and the proxied API. | [Compose release](../docker-compose.yml), [deployment guide](../docs/06-ship/deployment.md), [seed script](../scripts/seed-demo.sh), and [smoke script](../scripts/smoke-test.sh). Local release verified. Public hosting pending. | Not recorded | Not recorded |
| 07 Document and Operate | Extend the README with measured results and setup. Write the demo, evidence pack, and scorecard. | GPT-6.2 Sol (Codex), effort unknown. The work required reconciling the published reports, runtime instructions and evidence log. | [README](../README.md), [demo](../docs/DEMO.md), this evidence pack, and [self-assessment](scorecard.md). The release and operator steps are in the deployment guide. | Not recorded | Not recorded |
| 08 Automate | The timeline calls for repeatable GitHub Actions checks. Requested CI, red-team gates, release publishing, live health checks, dependency updates and a repository skill. | GPT-6.2 Sol (Codex), effort unknown. The work combined CI configuration and verification with an isolated PR reporting boundary. | [Automation pipeline](../docs/08-automate/pipeline.md), [workflow definitions](../.github/workflows), and [red-team skill](../.agents/skills/redteam-run/SKILL.md). Hosted runs are pending. | Not recorded | Not recorded |

## Model and reasoning effort summary

| Recorded model | Used for | Observed effort | Repository policy and fit |
| --- | --- | --- | --- |
| GPT-6 (Codex) | Initial scope, design, backend build, card-review fix | Unknown | Low fits scaffold and configuration. High fits threat modelling, detection and security review. |
| GPT-6.2 Sol (Codex) | Frontend, verification, hardening, release and documentation | Unknown | Medium fits UI and test execution. High fits corpus and security reasoning. Low fits straightforward documentation. |

The records show the model names and the reason for each task choice. There is no recorded comparison of effort settings. [Model and effort policy](../AGENTS.md#model-and-reasoning-effort-policy) · [Task log](codex-log.md)

## Codex features

| Feature | Evidence |
| --- | --- |
| `AGENTS.md` | Applied contributor guidance for synthetic data, fail-closed screening, tests, and review. [Instructions](../AGENTS.md) |
| Skills | Used the OpenAI docs and skill-creator guidance in Stage 8 to build [$redteam-run](../.agents/skills/redteam-run/SKILL.md). |
| `@codex review` | The owner supplied the card-boundary and benign-warning findings. Codex added regressions for both. [Review history in the log](codex-log.md) |
| GitHub Actions | Configured in Stage 8. Hosted results are pending. [Workflow directory](../.github/workflows) |
| Codex scheduled tasks | No Codex task is recorded. The [in-application integrity job](../backend/src/main/java/com/examplebank/bankguard/audit/IntegrityJob.java) runs as part of BankGuard. |

## Reflection

Scaffolding, small configuration edits and formatting existing findings suit a lower-effort pass because the expected output is explicit and easy to check. Deeper reasoning paid off in separating the two fail-closed boundaries, serialising concurrent audit appends, and tracing the difference between an attack miss and a scoring bug. Those examples explain where higher effort would be valuable. The log leaves observed effort unknown.
