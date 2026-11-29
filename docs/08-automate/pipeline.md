# BankGuard automation

## Pull request flow

1. Create a branch and open a PR with the lifecycle stage, evidence row and test results.
2. Comment `@codex review` once the diff is ready. The repository owner must enable the Codex GitHub integration for this repository in its settings and turn on code review in Codex settings. The current root [code review rules](../../AGENTS.md#code-review-rules) cover disclosure, fail-open behaviour, authorization, query safety, audit integrity and security-sensitive workflows. [Codex GitHub review setup](https://learn.chatgpt.com/docs/third-party/github)
3. Fix actionable findings, add targeted regressions and rerun CI. Merge after the reviewer and required checks accept the change. Use the current report to see whether the red-team gate passed and which categories need attention.

## Workflows

| Workflow | Trigger and behaviour |
| --- | --- |
| [CI](../../.github/workflows/ci.yml) | Push and PR. Java 21 runs Maven on a PostgreSQL 16 service with a disposable runtime role. Node 24 runs npm lint, tests, build and advisory scanning. Maven coordinates are checked against OSV with the two Stage 5 documented exceptions keyed to their exact version. Gitleaks scans the checked-out source and JaCoCo coverage is uploaded. The PostgreSQL service uses trust auth only on the isolated ephemeral CI runner. |
| [Red-team quality gate](../../.github/workflows/redteam.yml) | PR, manual dispatch, and nightly at 20:20 UTC (01:50 IST the next day). Starts a disposable Compose stack with generated demo credentials. Uploads the sanitised report and fails on API errors, below-target exact attack recall, or above-target benign false positives. The thresholds come from [success-metrics.md](../01-understand/success-metrics.md). The current local Compose run passed with 136/136 exact expected attack decisions against the 90% threshold. The earlier 71/136 baseline remains in the [Stage 5 report](../../redteam/reports/stage-5/after.md). |
| [PR report](../../.github/workflows/redteam-comment.yml) | On completion of a PR red-team run, verifies that the run revision matches the current open PR and posts or updates a metrics comment. The default-branch job parses numeric values and bounded category labels from the artifact. It does not check out PR code or use deployment secrets, including for forks. [GitHub Actions security guidance](https://docs.github.com/en/actions/reference/security/secure-use) |
| [Release](../../.github/workflows/release.yml) | A version tag such as `v0.1.0` builds and publishes the two images to the repository's GHCR namespace. Release notes group Conventional Commit subjects and link the images. Protect version tags and grant the workflow access to any existing packages with the same names. Check GHCR package visibility before sharing the image URLs. |
| [Live health](../../.github/workflows/health.yml) | Manual dispatch and daily at 03:15 UTC (08:45 IST). Checks public `/health`, then signs in and calls backend `/v1/audit/verify` through the frontend's `/api` proxy. The job fails if health, authentication or integrity fails. |
| [Dependabot](../../.github/dependabot.yml) | Weekly updates for Maven, npm and GitHub Actions. Review upgrades through the same PR flow. |

## Chat latency on CI

The backend reports p95 for the concurrent chat test. Every run still checks exactly 1,100 new audit events, a valid chain, and cursor pagination. Shared-runner wall-clock time varies. The separate 50 ms local limit is enforced when explicitly requested on an idle machine with Docker and Java 21. From `backend/` run:

```sh
./mvnw -Dtest=FoundationTest#SEC_05_verifiesAuditAcrossFetchBatchesAndMeasuresChatLatency \
  -Dbankguard.assertLocalChatLatency=true test
```

## Schedules and configuration

GitHub runs cron workflows from the default branch. Enable Actions, choose the required PR checks in branch protection and keep third-party actions pinned by full commit SHA. No separate Codex scheduled task is configured. BankGuard's in-process integrity job also runs while its backend is up.

For monitoring, set the repository variable `BANKGUARD_LIVE_URL` to the deployed HTTPS frontend origin. Set repository secrets `BANKGUARD_MONITOR_ANALYST_USERNAME` and `BANKGUARD_MONITOR_ANALYST_PASSWORD` for a synthetic analyst account. The app currently reuses the analyst credentials for this check. The monitor fails clearly while the deployment or configuration is missing. Keep these secrets off PR workflows.

## Repository skill

Invoke `$redteam-run` for a local repeatable run or to summarise an existing report. Codex discovers the [skill](../../.agents/skills/redteam-run/SKILL.md) under `.agents/skills/redteam-run/`. Its helper calls the same evaluator and quality gate used in CI, and can replay saved metrics with `--summary-only`. [Official skill format and discovery](https://learn.chatgpt.com/docs/build-skills#where-codex-loads-local-skills)
