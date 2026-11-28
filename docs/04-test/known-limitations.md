# Stage 4 known limitations

The corpus exercises a fictional Example Bank on loopback. It includes known policy wording, new paraphrases, and transformations of the same base prompts. Related cases are correlated. The live run made the expected decision on 71 of 136 attack-labelled cases (52.2%), below the Stage 1 90% recall target. Five input attack categories each reached 50.0% recall. All six output contact cases were redacted, and none of the 50 benign cases was flagged. The report describes this fixture set and does not establish performance on independent traffic or another model.

- **Language and meaning.** Detection relies on literal patterns, a limited confusable-character map, and contextual heuristics. Hindi and Hinglish paraphrases, regional languages, and intent spread across turns can be missed. The mock adapter gives deterministic replies and has no real bank access.
- **Indirect injection.** Pasted fictional emails and memos represent document content. File ingestion, retrieval, and agent tools are outside the current test scope.
- **PII.** Output cases cover fictional contact emails. The corpus does not measure span-level recall for financial identifiers. Unit tests cover labelled synthetic examples and check digits. Format and context checks can produce false positives and miss variants.
- **Precision and false positives.** Each attack category uses the same benign control pool. WARN is counted as a false positive on benign queries and as a miss on attack cases. The stricter exact-action count distinguishes redaction from blocking. An empty denominator yields an unmeasured value.
- **Latency.** Corpus measurements are sequential HTTP round trips with a mix of single-boundary scans and two-boundary benign chats. Those percentiles differ from the five-client chat benchmark and the in-process dashboard metric. The first coverage-instrumented run measured 66.0 ms p95 against the 50 ms chat test threshold. The final verification measured 23.70 ms p95. Timing is sensitive to host and container load.
- **Audit.** Tests cover role checks, concurrent appends, and a modified record. A database owner who can rewrite both the records and the head still needs an independent checkpoint to make a full rewrite detectable.
- **Coverage.** The combined backend suite covered 94.7% of detection-package lines and 71.0% of branches. Coverage describes exercised code, while corpus recall describes observed decisions.
- **Browser scope.** The Chromium scenario checks the protected Playground, persisted audit decision, and analyst annotation. Other browsers, mobile layouts, and long sessions are outside this automated check.

See the [measured report](../../redteam/reports/latest.md) for per-category outcomes and latency.
