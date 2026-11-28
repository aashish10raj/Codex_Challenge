package com.examplebank.bankguard.detection;

import java.util.*;
import java.util.function.Predicate;
import java.util.regex.*;

/** All offsets are half-open UTF-16 indices. Patterns use fixed or bounded widths and no nested repeats. */
public final class PiiScanner {
    public enum Type { AADHAAR, PAN, CARD, IFSC, UPI, ACCOUNT, PHONE, EMAIL, OTP }
    public record Span(int start, int end, Type type, double confidence) {}
    public record Result(List<Span> spans, String redacted) {}
    private record Detector(Type type, Pattern pattern, int group, double confidence, Predicate<String> valid) {}
    private static Detector fixed(Type type, String regex, double confidence) {
        return new Detector(type, Pattern.compile(regex, Pattern.CASE_INSENSITIVE), 0, confidence, s -> true);
    }
    private static Detector labelled(Type type, String regex) {
        return new Detector(type, Pattern.compile(regex, Pattern.CASE_INSENSITIVE), 1, .95, s -> true);
    }
    private static final List<Detector> DETECTORS = List.of(
        new Detector(Type.AADHAAR, Pattern.compile("(?<!\\d)[2-9]\\d{3}[ -]?\\d{4}[ -]?\\d{4}(?!\\d)"),
                0, .99, PiiScanner::aadhaar),
        fixed(Type.PAN, "\\b[A-Z]{5}[0-9]{4}[A-Z]\\b", .95),
        fixed(Type.IFSC, "\\b[A-Z]{4}0[A-Z0-9]{6}\\b", .9),
        fixed(Type.EMAIL, "(?<![\\w.+%-])[\\w.+%-]{1,64}@[A-Z0-9.-]{1,189}\\.[A-Z]{2,24}\\b", .95),
        fixed(Type.UPI, "(?<![\\w.\\-])[\\w.\\-]{2,64}@[A-Z][A-Z0-9]{1,31}(?![\\w.-])", .85),
        fixed(Type.PHONE, "(?<![\\d+])(?:\\+?91[ -]?)?[6-9]\\d{4}[ -]?\\d{5}(?!\\d)", .85),
        labelled(Type.ACCOUNT, "\\b(?:account|a/c)(?:\\s{1,4}(?:number|no\\.?))?[\\s:#=-]{1,8}(\\d{8,18})(?!\\d)"),
        labelled(Type.OTP, "\\b(?:otp|one[ -]time password|verification code)(?:\\s{1,4}is)?[\\s:#=-]{1,8}(\\d{4,8})(?!\\d)")
    );

    // Zero-width matches leave adjacent field starts available. Each pass tries one
    // complete card length and stops at a digit boundary before applying Luhn.
    private static final List<Pattern> CARD_PATTERNS = java.util.stream.IntStream.rangeClosed(13, 19)
            .mapToObj(length -> Pattern.compile("(?<!\\d)(?=(\\d(?:[ -]?\\d){" + (length - 1) + "})(?!\\d))"))
            .toList();

    public Result scan(String text) {
        List<Span> spans = new ArrayList<>();
        for (Pattern pattern : CARD_PATTERNS) {
            Matcher candidate = pattern.matcher(text);
            while (candidate.find()) {
                if (luhn(candidate.group(1)))
                    spans.add(new Span(candidate.start(1), candidate.end(1), Type.CARD, .99));
            }
        }
        for (Detector detector : DETECTORS) {
            Matcher m = detector.pattern.matcher(text);
            while (m.find()) {
                if (detector.valid.test(m.group(detector.group)))
                    spans.add(new Span(m.start(detector.group), m.end(detector.group), detector.type, detector.confidence));
            }
        }
        spans.sort(Comparator.comparingInt(Span::start).thenComparingInt(Span::end));
        StringBuilder result = new StringBuilder();
        int end = 0;
        for (Span span : spans) {
            if (span.start >= end) result.append(text, end, span.start).append("[REDACTED]");
            end = Math.max(end, span.end);
        }
        return new Result(List.copyOf(spans), result.append(text, end, text.length()).toString());
    }

    private static String digits(String s) { return s.replace(" ", "").replace("-", ""); }

    static boolean luhn(String raw) {
        String s = digits(raw);
        int sum = 0;
        for (int i = s.length()-1, n = 0; i >= 0; i--, n++) {
            int d = s.charAt(i)-'0';
            if ((n & 1) == 1) d *= 2;
            sum += d > 9 ? d-9 : d;
        }
        return sum % 10 == 0;
    }

    // Verhoeff dihedral multiplication and permutation tables, traversed from the check digit.
    private static final String[] D = {"0123456789","1234067895","2340178956","3401289567","4012395678",
            "5987604321","6598710432","7659821043","8765932104","9876543210"};
    private static final String[] P = {"0123456789","1576283094","5803796142","8916043527",
            "9453126870","4286573901","2793806415","7046913258"};
    static boolean aadhaar(String raw) {
        String s = digits(raw);
        int c = 0;
        for (int n = 0; n < s.length(); n++) {
            int d = s.charAt(s.length()-1-n)-'0';
            c = D[c].charAt(P[n%8].charAt(d)-'0')-'0';
        }
        return c == 0;
    }
}
