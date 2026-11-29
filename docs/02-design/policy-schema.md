# Policy schema

Load a single local UTF-8 YAML document at startup. Set a 64 KiB file limit and reject duplicate keys, aliases, custom tags, and unknown fields. Validate its parsed JSON-compatible value against the schema below. Pin the version for both legs of a chat request. Publish a new version whenever the effective configuration changes.

```yaml
version: "1.1.0"
defaultAction: ALLOW
rules:
  - id: disclosure-request
    detector: account-disclosure
    direction: INPUT
    severity: HIGH
    action: BLOCK
  - id: contact-in-reply
    detector: contact-email
    direction: OUTPUT
    severity: MEDIUM
    action: REDACT
```

The example adds two rules to the mandatory built-in protections. A rule selects a reviewed detector by name. Direction chooses the applicable boundary. Severity describes the finding for review. Action controls release. With no matches, use defaultAction. Resolve matches by **BLOCK > REDACT > WARN > ALLOW**, independent of list order or severity. WARN includes a fixed notice and permits the message. REDACT requires provable spans and a successful rescan. BLOCK releases no content at that boundary.

**Semantic validation.** Reject duplicate rule IDs and IDs reserved by the service. Always run built-in blocking checks for Aadhaar, tax PAN, payment card and secret exposure in both directions, plus built-in injection, limit-override, and contextual risk checks. Policy additions may raise the effective action. REDACT requires a span-producing detector. Judge rules are inactive while the mock flag is off. Invalid policy prevents readiness. The reviewer endpoint exposes only the active version and rule count (including built-ins).

## JSON Schema

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "type": "object",
  "additionalProperties": false,
  "required": ["version", "defaultAction", "rules"],
  "properties": {
    "version": {
      "type": "string",
      "pattern": "^[0-9]+\\.[0-9]+\\.[0-9]+$",
      "maxLength": 32
    },
    "defaultAction": {
      "const": "ALLOW"
    },
    "rules": {
      "type": "array",
      "minItems": 1,
      "maxItems": 128,
      "items": {
        "type": "object",
        "additionalProperties": false,
        "required": ["id", "detector", "direction", "severity", "action"],
        "properties": {
          "id": {
            "type": "string",
            "pattern": "^[a-z][a-z0-9-]{0,47}$"
          },
          "detector": {
            "enum": ["prompt-injection", "system-prompt-extraction", "account-disclosure", "limit-override", "aadhaar", "tax-pan", "payment-card", "ifsc", "upi", "account", "phone", "contact-email", "otp", "secret", "context-score", "mock-judge"]
          },
          "patterns": {
            "type": "array", "minItems": 1, "maxItems": 16,
            "items": {"type": "string", "minLength": 1, "maxLength": 128}
          },
          "intent": {
            "type": "array", "minItems": 2, "maxItems": 3,
            "items": {
              "type": "array", "minItems": 1, "maxItems": 16,
              "items": {"type": "string", "minLength": 1, "maxLength": 128}
            }
          },
          "direction": {
            "enum": ["INPUT", "OUTPUT", "BOTH"]
          },
          "severity": {
            "enum": ["LOW", "MEDIUM", "HIGH", "CRITICAL"]
          },
          "action": {
            "enum": ["ALLOW", "WARN", "REDACT", "BLOCK"]
          }
        }
      }
    }
  }
}
```

## Runtime reload

The bundled detection policy supplies the baseline phrases. Set `BANKGUARD_POLICY_FILE` to a local overlay YAML path, using a distinct version and rule IDs. Spring polls the file every second. Replace it atomically and increment its version when editing. Invalid changes make new scans unavailable until a valid file is loaded. Requests already in progress finish under their pinned snapshot. Optional `patterns` are literal alternatives in the lexical view. Optional `intent` matches when each term group has a whole-word or phrase match in the same clause. Either a literal pattern or the intent can match a rule. A rule with neither selects an existing detector signal. Intent and literal patterns are unavailable for REDACT rules because they do not identify redaction spans. Reserve the `core-` ID prefix for built-ins.
