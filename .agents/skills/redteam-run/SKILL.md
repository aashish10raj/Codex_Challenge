---
name: redteam-run
description: Run or summarise BankGuard's synthetic red-team suite against a local Example Bank stack. Use for acceptance checks, detection regressions, or red-team evidence. Keep the suite on loopback.
---

# Run BankGuard's synthetic red-team suite

1. Start the local Compose stack with the environment described in the deployment guide. Export the demo analyst username, password and service API key without printing them.
2. Run `scripts/run-and-summarize.sh` from this skill folder (or use its repository-relative path). It defaults to `http://127.0.0.1:8080/api`. Pass a loopback base URL as its first argument to use another local instance.
3. Read the sanitised `redteam/reports/latest.md` and `latest.json`. For a saved run, use `scripts/run-and-summarize.sh --summary-only`.
4. Report exact attack recall and benign false-positive rate with their denominators, per-category metrics, p95 HTTP latency and execution errors. Distinguish a threshold failure from a startup or API failure. Keep prior stage baselines available for comparison.

The helper uses the existing BankGuard runner and thresholds in `docs/01-understand/success-metrics.md`. Keep prompts, replies, matched data, and credentials out of summaries.
