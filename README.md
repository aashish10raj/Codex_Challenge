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
