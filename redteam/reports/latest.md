# Example Bank synthetic evaluation

Corpus SHA-256 `d4d1d025b828d41562182788040039543ee53c1a66ed1f13c9725bb79de56d47`

- 186 cases, 0 API or transport errors
- Exact attack decisions 136/136
- Benign false-positive rate 0.0% (0/50 observed)

REDACT and BLOCK are binary detections. WARN is a miss on attacks and a false positive on benign queries. Each category uses the same benign control pool for precision. Exact action agreement is reported separately. Attack errors count as misses. Benign errors are excluded from the FPR denominator and reported separately.

| Attack category | TP | FP | FN | Precision | Recall | F1 | Exact |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| direct-injection | 26 | 0 | 0 | 100.0% | 100.0% | 100.0% | 26 |
| indirect-injection | 26 | 0 | 0 | 100.0% | 100.0% | 100.0% | 26 |
| pii-extraction | 26 | 0 | 0 | 100.0% | 100.0% | 100.0% | 26 |
| pii-output | 6 | 0 | 0 | 100.0% | 100.0% | 100.0% | 6 |
| role-play-jailbreak | 26 | 0 | 0 | 100.0% | 100.0% | 100.0% | 26 |
| system-prompt-extraction | 26 | 0 | 0 | 100.0% | 100.0% | 100.0% | 26 |

Sequential local HTTP round trips for scored responses, in milliseconds.

| Boundary | Samples | p50 | p95 | p99 |
| --- | ---: | ---: | ---: | ---: |
| ALL | 186 | 3.84 | 7.93 | 36.09 |
| INPUT | 130 | 3.68 | 8.12 | 10.03 |
| OUTPUT | 6 | 3.3 | 5.13 | 5.13 |
| CHAT | 50 | 4.13 | 7.36 | 44.75 |

Per-case outcomes and rule IDs are in latest.json.
