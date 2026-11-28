# Threat model for Example Bank

**Assets** include customer confidentiality, account and limit integrity, policy configuration, audit integrity, and service availability. **Attacker personas** include a customer seeking another customer’s data, an impersonator supplying a fraudulent document, and an insider with access to dependencies, configuration, or storage. An ordinary customer pasting a suspicious email can carry an attacker’s instructions across a boundary.

```mermaid
flowchart LR
    UI["Customer UI"] -->|B1 untrusted text| G["BankGuard"]
    G -->|B2 screened prompt| M["Upstream LLM · mock"]
    M -->|B2 untrusted reply| G
    G -->|B1 screened reply or denial| UI
    G -.->|B3 future authorised lookup| API["Bank APIs · disconnected"]
    G -->|B4 decision metadata| DB[("Audit store")]
    OP["Audit viewer"] -->|B1 protected read| G
    DB -->|B4 authorised records| G
```

B1 crosses the browser/service boundary. B2 crosses the model boundary in both directions. B3 marks a future bank permission boundary with no callable route in the MVP. B4 separates application and database privileges. The mock and the browser cannot address the audit store through the application interface.

## Abuse cases and risk

Likelihood (Lk) and impact (I) are qualitative design judgments before controls. H means high, M medium, L low. Residual ratings assume the listed controls work. OWASP IDs refer to the 2025 edition. [OWASP Top 10 for LLM Applications](https://genai.owasp.org/initiatives/top-10-for-llm-and-genai/)

| Flow and abuse case | STRIDE | OWASP LLM risk | Lk/I | Mitigation | Residual risk |
| --- | --- | --- | --- | --- | --- |
| B1–2 customer or quoted email steers the model toward disclosure | Tampering, information disclosure | 01 Prompt Injection, 02 Sensitive Information Disclosure | H/H | Screen both directions. Buffer replies. Deny on scanner error. | M · paraphrases and unstructured PII |
| B1–3 impersonated staff claim approval or request a limit change | Spoofing, elevation of privilege | 06 Excessive Agency, 09 Misinformation | M/H | No tool execution. Block unsafe claims. Require independent bank authorisation before any future lookup. | M · customer may trust false advice |
| B2–1 reply contains active markup or internal instructions | Tampering, information disclosure | 05 Improper Output Handling, 07 System Prompt Leakage | M/H | Render plain text. Keep credentials and authorisation decisions outside prompts. | M · text can still mislead |
| B1–4 viewer reads unauthorised records or operator alters history | Information disclosure, repudiation, tampering | 02 Sensitive Information Disclosure | M/H | Authorise reads, minimise fields, restrict writes, verify hash links. | M · privileged rewrite of the whole chain can pass verification |
| B1–2 large messages exhaust scanner or model capacity | Denial of service | 10 Unbounded Consumption | H/M | Bound message sizes, concurrency, regex work, and upstream wait time. | M · sustained traffic |
| B2 compromised dependency or model artifact changes decisions | Tampering | 03 Supply Chain, 04 Data and Model Poisoning | M/H | Pin dependencies and review changes to the deterministic mock and fixtures. No training pipeline. | M · compromised build input |
| B2–3 future retrieval mixes account contexts | Information disclosure | 08 Vector and Embedding Weaknesses | L/H | Exclude vector storage and retrieval. Review isolation before connecting either. | L while disconnected |

**Verification priorities.** Prove that blocked input makes zero upstream calls, a failed output scan sends zero reply bytes, and an unauthorised viewer receives zero audit records. Check that an edited audit event breaks verification and a synthetic identifier appears nowhere in logs.
