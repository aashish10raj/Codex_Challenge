package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.*;
import java.util.*;
import java.util.regex.Pattern;

public final class RuleScanner {
    private static final Pattern CLAUSE_BREAK = Pattern.compile("[.!?।]++");
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public record Rule(String id, String detector, String direction, Severity severity, Action action,
                       List<String> patterns, List<List<String>> intent) {
        public Rule {
            patterns = List.copyOf(patterns);
            intent = intent.stream().map(List::copyOf).toList();
        }
    }
    public record Snapshot(String version, List<Rule> rules) {
        public Snapshot { rules = List.copyOf(rules); }
    }

    // Alternatives are bounded literal substrings, never executable policy-supplied regex.
    static boolean matches(Rule rule, String lexical, Direction direction, Set<String> signals) {
        if (!rule.direction().equals("BOTH") && !rule.direction().equals(direction.name())) return false;
        if (rule.patterns().isEmpty() && rule.intent().isEmpty()) return signals.contains(rule.detector());
        if (rule.patterns().stream().anyMatch(lexical::contains)) return true;
        return !rule.intent().isEmpty() && CLAUSE_BREAK.splitAsStream(lexical).anyMatch(clause ->
                rule.intent().stream().allMatch(group ->
                        group.stream().anyMatch(term -> containsTerm(clause, term))));
    }

    private static boolean containsTerm(String clause, String term) {
        for (int start = clause.indexOf(term); start >= 0; start = clause.indexOf(term, start + 1)) {
            int end = start + term.length();
            if ((start == 0 || !wordCharacter(clause.codePointBefore(start)))
                    && (end == clause.length() || !wordCharacter(clause.codePointAt(end)))) return true;
        }
        return false;
    }

    private static boolean wordCharacter(int codePoint) {
        int kind = Character.getType(codePoint);
        return Character.isLetterOrDigit(codePoint) || kind == Character.NON_SPACING_MARK
                || kind == Character.COMBINING_SPACING_MARK || kind == Character.ENCLOSING_MARK;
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
