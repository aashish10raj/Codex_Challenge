package com.examplebank.bankguard.detection;

import java.util.regex.Pattern;

public final class SecretScanner {
    // Fixed prefixes and bounded value alphabets. No wildcard or recursive alternatives.
    private static final Pattern CREDENTIAL = Pattern.compile(
            "(?i)(?:\\b(?:bearer\\s{1,4}|(?:api[_ -]?key|access[_ -]?token|secret[_ -]?key)[\"']?[\\s:=]{1,8}[\"']?)[A-Z0-9._~+/=-]{8,512}"
            + "|\\b(?:sk-|ghp_|gho_|xox[bp]-)[A-Z0-9_-]{12,256}|\\b(?:AKIA|ASIA)[A-Z0-9]{16}\\b"
            + "|\\beyJ[A-Z0-9_-]{4,256}\\.[A-Z0-9_-]{4,512}\\.[A-Z0-9_-]{8,256})");
    public boolean matches(String text) { return CREDENTIAL.matcher(text).find(); }
}
