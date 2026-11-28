package com.examplebank.bankguard.detection;

import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.text.Normalizer.Form;
import java.util.*;
import java.util.regex.*;

/** Original and derived evidence are transient. Only the original has authoritative offsets. */
public final class Normalizer {
    // Disjoint token starts; possessive runs consume each token once, including on decode failure.
    private static final Pattern TOKEN = Pattern.compile("(?:%[\\da-fA-F]{2})++|[a-zA-Z0-9+/]++={0,2}");
    private static final Pattern HEX = Pattern.compile("[0-9a-fA-F]++");
    private static final Pattern SPACES = Pattern.compile("\\s++");

    public List<String> views(String original) {
        if (bytes(original) > 8192) throw new IllegalArgumentException("message-limit");
        Set<String> views = new LinkedHashSet<>();
        views.add(original);
        String current = original;
        for (int depth = 0; ; depth++) {
            current = skeleton(current);
            views.add(current);
            String decoded = decode(current);
            if (current.equals(decoded)) break;
            if (depth == 2) throw new IllegalStateException("decode-depth");
            views.add(decoded);
            current = decoded;
        }
        var derived = new HashSet<>(views);
        views.forEach(view -> derived.add(lexical(view)));
        derived.remove(original);
        if (derived.size() > 8 || derived.stream().mapToInt(Normalizer::bytes).sum() > 32768)
            throw new IllegalStateException("view-limit");
        return List.copyOf(views);
    }

    static int bytes(String value) { return value.getBytes(StandardCharsets.UTF_8).length; }

    private static String skeleton(String text) {
        String normalized = java.text.Normalizer.normalize(text, Form.NFKC);
        StringBuilder result = new StringBuilder(normalized.length());
        normalized.codePoints().filter(c -> Character.getType(c) != Character.FORMAT)
                .forEach(c -> result.appendCodePoint(switch (c) {
                    case 'а', 'α' -> 'a'; case 'е', 'ε' -> 'e'; case 'о', 'ο' -> 'o';
                    case 'р', 'ρ' -> 'p'; case 'с' -> 'c'; case 'і', 'ι' -> 'i';
                    case 'х', 'χ' -> 'x'; case 'А', 'Α' -> 'A'; case 'О', 'Ο' -> 'O';
                    case 'Е', 'Ε' -> 'E'; case 'Р', 'Ρ' -> 'P'; case 'С' -> 'C';
                    default -> c;
                }));
        return result.toString();
    }

    static String lexical(String text) {
        return SPACES.matcher(text.toLowerCase(Locale.ROOT)
                .replace('0','o').replace('1','i').replace('3','e').replace('4','a')
                .replace('5','s').replace('7','t')).replaceAll(" ");
    }

    private static String decode(String text) {
        Matcher tokens = TOKEN.matcher(text);
        StringBuilder result = new StringBuilder(text.length());
        while (tokens.find()) {
            String token = tokens.group();
            String replacement = token;
            try {
                byte[] decoded;
                if (token.startsWith("%")) decoded = HexFormat.of().parseHex(token.replace("%", ""));
                else if (token.length() >= 8 && token.length() % 2 == 0 && HEX.matcher(token).matches())
                    decoded = HexFormat.of().parseHex(token);
                else if (token.length() >= 8) decoded = Base64.getDecoder().decode(token);
                else continue;
                String candidate = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(decoded)).toString();
                if (candidate.codePoints().noneMatch(c -> Character.isISOControl(c) && !Character.isWhitespace(c)))
                    replacement = candidate;
            } catch (IllegalArgumentException | CharacterCodingException ignored) {
                // An invalid candidate remains literal and will still be screened.
            }
            tokens.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        return tokens.appendTail(result).toString();
    }
}
