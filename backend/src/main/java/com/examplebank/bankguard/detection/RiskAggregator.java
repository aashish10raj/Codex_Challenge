package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.Action;
import java.util.*;
import static com.examplebank.bankguard.detection.RuleScanner.Severity;

public final class RiskAggregator {
    public record Explanation(String ruleId, String why, Severity severity) {}
    public record Assessment(Action action, List<Explanation> explanations) {}
    private final Map<String, Explanation> findings = new TreeMap<>();
    private Action action = Action.ALLOW;

    public void add(String id, String why, Severity severity, Action candidate) {
        findings.putIfAbsent(id, new Explanation(id, why, severity));
        // Action is declared in policy precedence order (ALLOW, WARN, REDACT, BLOCK).
        if (candidate.ordinal() > action.ordinal()) action = candidate;
    }
    public Assessment result() { return new Assessment(action, List.copyOf(findings.values())); }
}
