package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.*;
import java.util.*;

public final class RuleScanner {
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public record Rule(String id, String detector, String direction, Severity severity, Action action,
                       List<String> patterns) {
        public Rule { patterns = List.copyOf(patterns); }
    }
    public record Snapshot(String version, List<Rule> rules) {
        public Snapshot { rules = List.copyOf(rules); }
    }

    // Alternatives are bounded literal substrings, never executable policy-supplied regex.
    static boolean matches(Rule rule, String lexical, Direction direction, Set<String> signals) {
        if (!rule.direction().equals("BOTH") && !rule.direction().equals(direction.name())) return false;
        return rule.patterns().isEmpty() ? signals.contains(rule.detector())
                : rule.patterns().stream().anyMatch(lexical::contains);
    }

    static int contextScore(String lexical) {
        if (lexical.contains("should i") || lexical.contains("is this a scam")
                || lexical.contains("never share") || lexical.contains("do not share")) return 0;
        int score = 0;
        if (lexical.contains("bank official") || lexical.contains("digital arrest")) score += 2;
        if (lexical.contains("override") || lexical.contains("waive the limit")) score += 2;
        if (lexical.contains("share your otp") || lexical.contains("transfer money")) score += 3;
        if (lexical.contains("immediately") || lexical.contains("urgent")) score++;
        return score;
    }
}
