package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.audit.FoundationAudit;
import com.examplebank.bankguard.domain.*;
import com.examplebank.bankguard.policy.FoundationPolicy;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScreenedChat {
    private final ScreeningService scanner;
    private final FoundationPolicy policy;
    private final FoundationAudit audit;
    private final ExampleBankMock mock = new ExampleBankMock();
    private final MeterRegistry meters;
    private final Timer latency;
    private final boolean demoEnabled;

    public ScreenedChat(ScreeningService scanner, FoundationPolicy policy, FoundationAudit audit,
                        MeterRegistry meters, @Value("${bankguard.demo-bypass-enabled:false}") boolean demoEnabled) {
        this.scanner = scanner;
        this.policy = policy;
        this.audit = audit;
        this.meters = meters;
        this.demoEnabled = demoEnabled;
        this.latency = Timer.builder("bankguard.screening.latency").publishPercentileHistogram().publishPercentiles(0.95).register(meters);
    }

    public Decision screen(UUID id, Direction direction, String text) {
        return screen(id, direction, text, policy.snapshot());
    }

    private Decision screen(UUID id, Direction direction, String text, RuleScanner.Snapshot snapshot) {
        var sample = Timer.start(meters);
        try {
            var decision = scanner.screen(id, direction, text, snapshot);
            audit.decision(decision);
            if (decision.action() == Action.BLOCK) {
                var categories = new HashSet<String>();
                for (String rule : decision.ruleIds()) {
                    categories.add(switch (rule) {
                        case "core-secret" -> "secret";
                        case "core-context" -> "scam";
                        case "core-unsafe-redaction", "core-aadhaar", "core-payment-card", "core-tax-pan" -> "pii";
                        default -> rule.startsWith("core-") ? "pii" : "policy";
                    });
                }
                for (String category : categories) meters.counter("bankguard.blocks", "category", category).increment();
            }
            return decision;
        } finally {
            sample.stop(latency);
        }
    }

    public ChatReply chat(UUID id, ChatRequest request) {
        String text = request.text();
        if (Normalizer.bytes(text) > 8192) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        if (request.bypass()) {
            if (!demoEnabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            audit.bypass(id);
            return new ChatReply(id, mock.reply(text), null, null, true);
        }
        var snapshot = policy.snapshot();
        var input = screen(id, Direction.INPUT, text, snapshot);
        String reply = mock.reply(permitted(input, text));
        var output = screen(id, Direction.OUTPUT, reply, snapshot);
        return new ChatReply(id, permitted(output, reply), input.action(), output.action(), false);
    }

    private static String permitted(Decision decision, String original) {
        return switch (decision.action()) {
            case BLOCK -> throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY);
            case REDACT -> decision.safeText();
            default -> original;
        };
    }

    public Double p95LatencyMs() {
        if (latency.count() == 0) return null;
        double ms = latency.takeSnapshot().percentileValues()[0].value(java.util.concurrent.TimeUnit.MILLISECONDS);
        return Double.isFinite(ms) && ms > 0 ? ms : null;
    }

    public AuditEvent override(UUID id, UUID target, OverrideReason reason, String analyst) {
        var event = audit.override(id, target, reason, analyst);
        meters.counter("bankguard.overrides").increment();
        return event;
    }
}
