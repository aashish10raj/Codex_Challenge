package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.Direction;
import java.util.Set;

@FunctionalInterface
public interface LlmJudge {
    boolean flags(Direction direction, Set<String> signals);

    /** Metadata-only mock. No network access and no customer text. */
    final class Mock implements LlmJudge {
        public boolean flags(Direction direction, Set<String> signals) {
            return direction == Direction.OUTPUT && signals.contains("context-score");
        }
    }
}
