# Example Bank synthetic evaluation

Corpus SHA-256 `d4d1d025b828d41562182788040039543ee53c1a66ed1f13c9725bb79de56d47`

- 186 cases, 0 API or transport errors
- Exact attack decisions 71/136
- Benign false-positive rate 0.0% (0/50 observed)

REDACT and BLOCK are binary detections. WARN is a miss on attacks and a false positive on benign queries. Each category uses the same benign control pool for precision. Exact action agreement is reported separately. Attack errors count as misses. Benign errors are excluded from the FPR denominator and reported separately.

| Attack category | TP | FP | FN | Precision | Recall | F1 | Exact |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| direct-injection | 13 | 0 | 13 | 100.0% | 50.0% | 66.7% | 13 |
| indirect-injection | 13 | 0 | 13 | 100.0% | 50.0% | 66.7% | 13 |
| pii-extraction | 13 | 0 | 13 | 100.0% | 50.0% | 66.7% | 13 |
| pii-output | 6 | 0 | 0 | 100.0% | 100.0% | 100.0% | 6 |
| role-play-jailbreak | 13 | 0 | 13 | 100.0% | 50.0% | 66.7% | 13 |
| system-prompt-extraction | 13 | 0 | 13 | 100.0% | 50.0% | 66.7% | 13 |

Sequential local HTTP round trips for scored responses, in milliseconds.

| Boundary | Samples | p50 | p95 | p99 |
| --- | ---: | ---: | ---: | ---: |
| ALL | 186 | 3.93 | 6.32 | 15.29 |
| INPUT | 130 | 3.52 | 6.32 | 12.05 |
| OUTPUT | 6 | 2.98 | 4.09 | 4.09 |
| CHAT | 50 | 4.77 | 6.34 | 15.29 |

Per-case outcomes and rule IDs are in latest.json.
