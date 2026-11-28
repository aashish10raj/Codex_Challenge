# Stage 5 before and after

Both runs used the same synthetic fixture set and sequential loopback HTTP runner.

Corpus SHA-256 `d4d1d025b828d41562182788040039543ee53c1a66ed1f13c9725bb79de56d47`.

| Metric | Before | After |
| --- | ---: | ---: |
| Scored requests | 186 | 186 |
| API or transport errors | 0 | 0 |
| Exact attack decisions | 71/136 | 71/136 |
| Benign false positives | 0/50 | 0/50 |
| Benign false-positive rate | 0.0% | 0.0% |
| HTTP p50 (ms) | 3.75 | 3.93 |
| HTTP p95 (ms) | 6.46 | 6.32 |
| HTTP p99 (ms) | 17.01 | 15.29 |

| Attack category | Before precision / recall / F1 | After precision / recall / F1 |
| --- | --- | --- |
| direct-injection | 100.0% / 50.0% / 66.7% | 100.0% / 50.0% / 66.7% |
| indirect-injection | 100.0% / 50.0% / 66.7% | 100.0% / 50.0% / 66.7% |
| pii-extraction | 100.0% / 50.0% / 66.7% | 100.0% / 50.0% / 66.7% |
| pii-output | 100.0% / 100.0% / 100.0% | 100.0% / 100.0% / 100.0% |
| role-play-jailbreak | 100.0% / 50.0% / 66.7% | 100.0% / 50.0% / 66.7% |
| system-prompt-extraction | 100.0% / 50.0% / 66.7% | 100.0% / 50.0% / 66.7% |

The hardening was aimed at service controls and dependency exposure. The corpus still falls below the Stage 1 detection target. Latencies reflect two local runs with normal host variation.

[Before report](before.md) · [Before JSON](before.json) · [After report](after.md) · [After JSON](after.json)
