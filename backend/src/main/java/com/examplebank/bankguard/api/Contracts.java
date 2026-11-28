package com.examplebank.bankguard.api;

import com.examplebank.bankguard.detection.RiskAggregator.Explanation;
import com.examplebank.bankguard.domain.Action;
import com.examplebank.bankguard.domain.Direction;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class Contracts {
    private Contracts() {}
    public record Message(@NotBlank String text) {}
    public record Credentials(@NotBlank @Size(max = 64) String username,
                              @NotBlank @Size(max = 256) String password) {}
    public record Session(String accessToken, String tokenType, int expiresIn, String role) {}
    public record Decision(UUID requestId, Direction direction, Action action, List<String> ruleIds,
                           String policyVersion, String safeText, List<Explanation> explanations) {}
    public record ChatReply(UUID requestId, String reply, Action inputAction, Action outputAction) {}
    public record RuleDetail(String ruleId, String severity) {}
    public record AuditEvent(UUID id, String seq, UUID requestId, Instant occurredAt, Direction direction,
                             Action action, String policyVersion, List<RuleDetail> ruleDetails) {}
    public record AuditPage(List<AuditEvent> items, String nextBefore) {}
    public record Integrity(boolean valid, long checked, String firstFailingSeq) {}
    public record Policy(String version, int ruleCount) {}
    public record Error(UUID requestId, String code) {}
}
