# Codex_Challenge
GFG OpenAI challenge Project

## BankGuard

BankGuard is an LLM firewall for banking chatbots. It screens customer prompts before they reach an upstream model and screens model responses before they reach the customer. The MVP targets prompt injection, jailbreaks, sensitive financial data, and bank policy violations. Its playground will use synthetic conversations and a mock chatbot for the fictional Example Bank.

| Layer | Planned stack |
| --- | --- |
| Firewall API | Spring Boot 3, Java 21, Maven |
| Audit storage | PostgreSQL 16, Flyway |
| Playground and audit UI | React, TypeScript, Vite |
| Deployment | Docker and Docker Compose |
| CI | GitHub Actions |

## Status

The repository scaffold, contributor guidelines, and evidence log are in place. Implementation, CI, and the runnable release are pending. See the [seven-day plan](docs/00-timeline.md) and [Codex evidence log](evidence/codex-log.md).

### Stage 3A backend foundation

The Java 21 backend now has eight API routes, JWT login, service-key authentication, and a Flyway-managed PostgreSQL audit schema. Screening currently returns **ALLOW for every validated message**. Chat returns a fixed Example Bank reply. Audit reads support the empty genesis chain only. Detection, audit appends, and full chain verification are pending.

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
