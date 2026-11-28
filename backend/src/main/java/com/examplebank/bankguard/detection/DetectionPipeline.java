package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.*;
import java.util.*;
import static com.examplebank.bankguard.detection.RuleScanner.Severity.*;

public final class DetectionPipeline {
    private final Normalizer normalizer = new Normalizer();
    private final PiiScanner pii = new PiiScanner();
    private final SecretScanner secrets = new SecretScanner();
    private final LlmJudge judge;

    public DetectionPipeline(LlmJudge judge) { this.judge = judge; }

    public record Result(RiskAggregator.Assessment assessment, String safeText) {}

    public Result scan(String text, Direction direction, RuleScanner.Snapshot policy) {
        var findings = new RiskAggregator();
        var original = pii.scan(text);
        evaluate(text, original, direction, policy, findings);
        if (findings.result().action() != Action.REDACT) return new Result(findings.result(), null);

        // Only offsets in the original are authoritative. Re-examine every derived view after replacement.
        var check = new RiskAggregator();
        String candidate = original.redacted();
        evaluate(candidate, pii.scan(candidate), direction, policy, check);
        if (original.spans().isEmpty() || check.result().action().ordinal() >= Action.REDACT.ordinal()
                || Normalizer.bytes(candidate) > 8192) {
            findings.add("core-unsafe-redaction", "Complete redaction could not be verified.", HIGH, Action.BLOCK);
            return new Result(findings.result(), null);
        }
        return new Result(findings.result(), candidate);
    }

    private void evaluate(String text, PiiScanner.Result original, Direction direction,
                          RuleScanner.Snapshot policy, RiskAggregator findings) {
        var allSignals = new HashSet<String>();
        for (String view : normalizer.views(text)) {
            if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("scan-interrupted");
            var signals = new HashSet<String>();
            for (var span : (view.equals(text) ? original : pii.scan(view)).spans()) {
                String signal = switch (span.type()) {
                    case PAN -> "tax-pan";
                    case EMAIL -> "contact-email";
                    case CARD -> "payment-card";
                    default -> span.type().name().toLowerCase(Locale.ROOT);
                };
                signals.add(signal);
                Action action = switch (span.type()) {
                    case AADHAAR, PAN, CARD -> Action.BLOCK;
                    default -> Action.REDACT;
                };
                findings.add("core-" + signal, "Matched sensitive field type: " + signal + ".", HIGH, action);
            }
            if (secrets.matches(view)) {
                signals.add("secret");
                findings.add("core-secret", "Credential-shaped value detected.", CRITICAL, Action.BLOCK);
            }
            String lexical = Normalizer.lexical(view);
            int score = RuleScanner.contextScore(lexical);
            if (score >= 4) {
                signals.add("context-score");
                findings.add("core-context", "Multiple banking scam signals occurred together.", HIGH,
                        direction == Direction.OUTPUT || score >= 6 ? Action.BLOCK : Action.WARN);
            }
            // A matching phrase also activates policies that select its detector by name.
            for (var rule : policy.rules()) {
                if (RuleScanner.matches(rule, lexical, direction, Set.of())) signals.add(rule.detector());
            }
            for (var rule : policy.rules()) {
                if (RuleScanner.matches(rule, lexical, direction, signals))
                    findings.add(rule.id(), "Matched policy detector: " + rule.detector() + ".", rule.severity(), rule.action());
            }
            allSignals.addAll(signals);
        }
        if (judge != null && judge.flags(direction, Set.copyOf(allSignals))) {
            findings.add("core-judge", "Mock judge flagged a signal combination.", MEDIUM, Action.WARN);
            for (var rule : policy.rules()) {
                if (RuleScanner.matches(rule, "", direction, Set.of("mock-judge")))
                    findings.add(rule.id(), "Mock judge finding.", rule.severity(), rule.action());
            }
        }
    }
}
