# Detection pipeline

Both scanners use the same bounded pipeline, with direction-specific rules. The output scanner sees the complete reply before any bytes reach the UI. Only original or safely redacted content may cross the next boundary.

| Order | Processing and limits | Threat addressed |
| --- | --- | --- |
| 1 · Normalisation | Preserve the original in memory and retain source spans for every derived view. Apply Unicode NFKC, strip zero-width controls in the detection view, fold selected homoglyphs to a reviewed ASCII skeleton, and fold common leetspeak in a separate lexical view. Keep a digit-preserving view for identifier checks. Decode syntactically valid base64, hex, or URL-encoded candidates to UTF-8 with at most two decoding steps per path. Normalise decoded text too. Cap derived views at eight and total derived text at 32 KiB per message. | Obfuscated instructions and disguised identifiers. Scanning the original alongside derived views protects literal identifiers and ordinary multilingual text from lossy folding. |
| 2 · Rules and regex | Apply versioned built-in matchers selected by YAML. Match identifier boundaries and validate structure or check digits where applicable. Separate Aadhaar, tax PAN, payment card, and secret findings. Use bounded or linear-time patterns reviewed for ReDoS. Emit rule IDs, typed spans, and direction in memory. | PII leakage, credential exposure, explicit policy overrides, and instructions embedded in pasted material. |
| 3 · Heuristics | Score independent signals once per family. Initial weights are 2 for claimed authority, 2 for a request to override policy, 3 for solicitation of a secret or transfer, and 1 for urgency. Flag scores ≥4 for policy evaluation. Use quotation, negation, direction, and fraud-reporting context to distinguish a safety question from endorsement. Context never suppresses a hard secret or PII match. | Indirect injection, jailbreaks, and digital-arrest, KYC-expiry, or fake-support scams that lack an exact phrase. Tune weights on development fixtures only. |
| 4 · Optional judge | A deployment feature flag defaults to off. The sole optional adapter is a deterministic in-process mock. It receives direction and signal IDs and returns a fixed risk finding or abstains. It cannot lower an existing decision or call an external model. An enabled judge error fails the scan closed. | Tests the interface for ambiguous cases. The mock provides no independent evidence of semantic detection quality. |

Malformed encoding candidates remain literal text for scanning. If a recognised candidate still needs decoding past the depth limit, or evaluating a candidate would exceed a work bound, withhold the message. Never silently skip unfinished work. Log only the stable failure code and request ID.

**Span safety.** For REDACT, map all sensitive findings back to the original, merge overlaps, replace with a fixed marker, and rescan once. Ambiguous mapping, remaining sensitive findings, or a new blocking decision withholds the whole message. Keep match values, decoded text, and offsets out of audit records. Test normalization collisions, benign mentions of scams, and output-only disclosures against the [Stage 1 metrics](../01-understand/success-metrics.md).


## Stage 3B implementation

The input and output endpoints return the action, rule IDs, policy version, and explanations containing fixed reasons and severities. Original UTF-16 spans and confidence values stay in the PII scanner. A transformed-only sensitive match that cannot be safely removed from the original blocks delivery. The proxy pins one policy version across both directions. Stage 3C commits each successful scan decision before returning it.

| Pattern family | Work bound |
| --- | --- |
| YAML phrases and heuristic signals | Literal substring comparisons over at most 8 KiB of original text, with at most 16 phrases of 128 characters per configured rule. |
| Aadhaar and card | Bounded digit groups with one optional separator per group. Apply Verhoeff to Aadhaar candidates. Check every complete card length from 13 through 19 at digit boundaries before applying Luhn, including when another numeric field follows. |
| PAN, IFSC, phone | Fixed-width fields, bounded country code and separator options. |
| Account and OTP | Fixed labels anchor short separator fields and bounded digit captures. |
| Email and UPI | Bounded local and domain parts separated by a literal at-sign. Each suffix has a finite length. |
| Secret tokens | Fixed credential prefixes or labels followed by bounded character classes. |
| Encoding candidates and whitespace | Possessive character runs and fixed two-digit percent escapes. Decoding is limited to two passes over valid printable UTF-8. |

A bounded worker pool enforces a per-scan deadline (500 ms by default, configurable with `BANKGUARD_SCAN_TIMEOUT_MS`). Overload, timeout, invalid policy, and unexpected errors return a safe 503. Enable the metadata-only mock judge with `BANKGUARD_MOCK_JUDGE=true`. The 50 ms p95 acceptance test measures local HTTP chat, including both scans, audit commits, and authentication.
