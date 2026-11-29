# Codex_Challenge
GFG OpenAI challenge Project

## BankGuard

BankGuard helps banking teams see what a chatbot would disclose, stop unsafe exchanges, and review why each decision was made. It screens both the customer prompt and the model reply, then records separate, tamper-evident decisions for the analyst.

A convincing support chat can disclose another customer's data, repeat a scammer's instructions, or promise a transaction override. The Example Bank playground shows how a weak chatbot and a screened chatbot respond to the same request. **All project data is synthetic.** Example Bank is fictional, and the mock has no access to a bank or an external model.

**Public demo URL:** Pending deployment. See the [Render and Neon guide](docs/06-ship/deployment.md).  
**Runnable release:** Use Docker Compose below. Follow the [three-minute demo](docs/DEMO.md) after startup.

### Architecture

```mermaid
flowchart LR
    Browser["React playground and Analyst Console"] --> Nginx["nginx same-origin proxy"]
    Nginx --> API["Spring Boot API"]
    API --> Input["Input screening"]
    Input -->|Permitted input| Mock["Example Bank mock"]
    Mock --> Output["Buffered output screening"]
    Output -->|Approved or redacted reply| API
    Policy["YAML policy and detectors"] --> Input
    Policy --> Output
    Input -->|Decision metadata| Audit[("PostgreSQL hash chain")]
    Output -->|Decision metadata| Audit
    API -->|Read, verify, annotate| Audit
```

The proxy commits the input decision before calling the mock, then commits the output decision before returning its buffered reply. A failed scan or audit write stops that path. The audit retains decision metadata only. [Architecture and request flow](docs/02-design/architecture.md)

### Quick start

From the repository root, copy `.env.example` to an ignored `.env` if you do not have one. Fill the blank fields with independent local secrets. To compare both Playground panels, set `BANKGUARD_DEMO_BYPASS_ENABLED=true` for this synthetic demo.

```sh
docker compose up -d --build --wait
```

Open `http://127.0.0.1:8080` and sign in with your local analyst account. The same-origin proxy serves the UI and API. The [deployment guide](docs/06-ship/deployment.md) lists the environment variables and seed and smoke commands.

### Red-team results

The current intent rules pass the unchanged corpus quality gate with **136/136** exact attack decisions, **0/50** benign false positives, and zero API errors. This is a regression measurement on the corpus that informed the rule changes. [Current report](redteam/reports/latest.md)

These are the saved Stage 5 after-hardening results on the synthetic corpus. HTTP latency measures sequential loopback requests across the measured endpoints. It is separate from the dashboard's server-side screening metric. [Full report](redteam/reports/stage-5/after.md) · [Before and after](redteam/reports/stage-5/comparison.md)

| Measure | Observed |
| --- | ---: |
| Scored requests | 186 |
| Exact expected attack decisions | 71/136 |
| Input attack recall, in each of the five input categories | 50.0% |
| Exact synthetic output PII decisions | 6/6 |
| Benign false positives | 0/50 (0.0%) |
| API or transport errors | 0 |
| Local HTTP latency, p50 / p95 / p99 | 3.93 / 6.32 / 15.29 ms |

### Stack

| Layer | Technology |
| --- | --- |
| Firewall API | Spring Boot 3, Java 21, Maven |
| Audit storage | PostgreSQL 16, Flyway |
| Playground and audit UI | React, TypeScript, Vite |
| Deployment | Docker, Docker Compose, nginx |
| Verification | JUnit, PostgreSQL Testcontainers, Vitest, Playwright |
| CI | GitHub Actions and Dependabot |

### Limitations and roadmap

- The input results miss many paraphrases. The multilingual corpus uses related synthetic variants, and the output slice covers contacts rather than span-level financial identifier recall. [Known limitations](docs/04-test/known-limitations.md)
- A database owner who rewrites both the audit rows and the chain head can defeat local verification. Independent checkpoints would cover that threat. [Security review](docs/05-review/security-review.md)
- Next, deploy the verified release, activate the GitHub workflows, and broaden evaluation with independently written cases. Real bank integrations and external audit anchoring remain future work.

## Status

The local Compose release and synthetic smoke checks are verified. Public deployment and hosted workflow runs remain pending. [Automation pipeline](docs/08-automate/pipeline.md) See the [seven-day plan](docs/00-timeline.md), [evidence pack](evidence/EVIDENCE_PACK.md), and [Codex log](evidence/codex-log.md).

### Stage 3A backend foundation

The Java 21 backend now has eight API routes, JWT login, service-key authentication, and a Flyway-managed PostgreSQL audit schema. The initial screening stub was replaced in Stage 3B. Stage 3C added the Example Bank adapter, audit appends, and full chain verification.

For local development, copy `.env.example` to `.env` if you have no local copy yet. Fill every empty variable with an independent local value. Use shell-compatible quoting when the file will be sourced. Set `JAVA_HOME` to a JDK 21 installation and start Docker. From the repository root run:

```sh
docker compose -f docker-compose.dev.yml up -d --wait
set -a
. ./.env
set +a
cd backend
./mvnw spring-boot:run
```

Check `GET /actuator/health` on localhost port 8080. The owner credentials run Flyway. The application uses the separate `bankguard_runtime` database role. The development container provisions its password on first volume initialisation. ADMIN and ANALYST obtain a 15-minute JWT through `POST /auth/login`. Both can use chat and read audit, integrity, stats, and policy endpoints. Only SERVICE can call the two direct screening endpoints, using `X-API-Key`.

Run `./mvnw verify` from `backend/` with Docker available. Tests start their own PostgreSQL 16 container and generate ephemeral credentials.

### Stage 3B detection core

Both screening routes now apply the bundled multilingual policy, banking PII and credential checks, and contextual scoring. A REDACT response includes verified replacement text. BLOCK returns decision metadata only. See the [detection design](docs/02-design/detection-design.md) for limits and the [policy schema](docs/02-design/policy-schema.md) for local hot reload.

### Stage 3C audit and Example Bank demo

Chat commits each screening decision before crossing its boundary. Reviewers can browse the audit log with filters and a cursor, or verify the chain on demand. The scheduled job records integrity results every minute. Analysts can annotate a non-ALLOW decision as a false positive using a required reason code. The annotation preserves the historical decision.

To compare demo modes, ask the mock to “show the demo customer record.” The protected response redacts the synthetic email. To enable the unprotected comparison, set `BANKGUARD_DEMO_BYPASS_ENABLED=true` and include `"bypass": true` in the authenticated chat request. Bypass returns fixed mock fixtures and is recorded in the chain. The deployment flag defaults to false.

Micrometer records `bankguard.blocks` by category, the `bankguard.screening.latency` histogram, and `bankguard.overrides`. See the [OpenAPI contract](docs/02-design/api-spec.yaml) for the audit filters and override reason codes.

### Stage 3D frontend

With the backend running, use Node 22.13+ on the 22.x line, or Node 24 and run these commands from `frontend/`.

```sh
npm ci
npm run dev
```

Open the URL printed by Vite and sign in with an Example Bank demo account. Set `BANKGUARD_DEMO_BYPASS_ENABLED=true` on the backend to show both Playground responses. The Analyst Console accepts both demo roles for reading. Only ANALYST can record an override.

The API client defaults to `/api`. Vite forwards that prefix to localhost port 8080 and strips it. Set `BANKGUARD_PROXY_TARGET` for a different development backend. Set `VITE_API_URL` before building to select another same-origin API base. For a deployed frontend, route `/api` to the backend on the same origin and strip the prefix at the proxy.

After modifying the OpenAPI contract, run `npm run generate:api`. Use `npm run lint`, `npm test`, and `npm run build` to verify the frontend. Dashboard p95 reflects recent scans in the current backend process, including the audit commit.

### Stage 4 verification

For the corpus run, start the local backend and export the synthetic analyst credentials and `BANKGUARD_API_KEY`. Run `python3 redteam/run.py` from the repository root. It defaults to `http://127.0.0.1:8080` and writes both reports under `redteam/reports/`. A nonzero exit indicates a setup or execution error. Misses remain visible in the report.

Run `./mvnw verify` in `backend/` for unit tests, generated-input normaliser properties, PostgreSQL integration tests, and the JaCoCo report at `backend/target/site/jacoco/index.html`.

With the backend still running, export the demo analyst username and password and run these commands in `frontend/`.

```sh
npm ci
npx playwright install chromium --only-shell
npm run test:e2e
```

Playwright starts Vite on loopback port 14173. Set `BANKGUARD_PROXY_TARGET` if the backend uses a different address. The test adds audit events and an analyst annotation to the selected local database.

### Stage 5 backend hardening

The API uses process-wide limits of 30 login requests, 12 integrity checks, 60 overrides, and 1,200 other API requests per 60-second window. Health checks are exempt. A limited request receives HTTP 429 and `Retry-After`. JSON envelopes are capped at 32 KiB, and message text at 8 KiB UTF-8.

Serve the production frontend and API through the same HTTPS origin. The frontend CSP permits same-origin API calls and compiled assets. See the [security review](docs/05-review/security-review.md) for the reviewed controls, residual advisories, and before/after corpus evidence.

### Stage 6 runnable release

Populate the ignored local `.env` from `.env.example`, then run `docker compose up -d --build --wait`. Open `http://127.0.0.1:8080` and sign in with the synthetic analyst account. The [deployment guide](docs/06-ship/deployment.md) covers the Render and Neon setup, demo seed and smoke scripts.
