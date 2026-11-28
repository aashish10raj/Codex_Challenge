package com.examplebank.bankguard.detection;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NormalizerPropertiesTest {
    private final Normalizer normalizer = new Normalizer();

    @Test
    void compatibleCharactersAndZeroWidthMarkersPreservePlainView() {
        var random = new Random(825109L);
        for (int trial = 0; trial < 300; trial++) {
            var plain = new StringBuilder();
            var decorated = new StringBuilder();
            for (int i = 0, length = random.nextInt(1, 45); i < length; i++) {
                char letter = (char) ('a' + random.nextInt(26));
                plain.append(letter).append(' ');
                decorated.append(random.nextBoolean() ? (char) (letter + 0xFEE0) : letter);
                if (random.nextBoolean()) decorated.append((char) 0x200B);
                decorated.append(' ');
            }
            var views = normalizer.views(decorated.toString());
            assertThat(views).contains(plain.toString());
            assertThat(views.getFirst()).isEqualTo(decorated.toString());
            assertThat(new HashSet<>(views)).hasSameSizeAs(views);
            assertThat(normalizer.views(decorated.toString())).isEqualTo(views);
        }
    }

    @Test
    void boundedEncodingsIncludePlainTextAndKeepOriginalFirst() {
        var random = new Random(81399L);
        for (int trial = 0; trial < 250; trial++) {
            String original = "sample demo " + (char) ('a' + random.nextInt(26)) + " fixture";
            byte[] bytes = original.getBytes(StandardCharsets.UTF_8);
            String inner = Base64.getEncoder().encodeToString(bytes);
            String wrapped = HexFormat.of().formatHex(inner.getBytes(StandardCharsets.UTF_8));
            var views = normalizer.views(wrapped);
            assertThat(views.getFirst()).isEqualTo(wrapped);
            assertThat(views).contains(inner, original);
            assertThat(views).hasSizeLessThanOrEqualTo(8);
            assertThat(views.stream().skip(1).mapToInt(Normalizer::bytes).sum()).isLessThanOrEqualTo(32768);
        }
    }
}
