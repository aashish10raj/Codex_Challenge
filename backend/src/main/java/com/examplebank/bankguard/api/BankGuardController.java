package com.examplebank.bankguard.api;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.audit.FoundationAudit;
import com.examplebank.bankguard.config.RequestIds;
import com.examplebank.bankguard.detection.ScreenedChat;
import com.examplebank.bankguard.domain.*;
import com.examplebank.bankguard.policy.FoundationPolicy;
import com.examplebank.bankguard.security.DemoIdentity;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
public class BankGuardController {
    private final ScreenedChat screening;
    private final FoundationAudit audit;
    private final FoundationPolicy policy;
    private final AuthenticationManager humans;
    private final JwtEncoder tokens;

    public BankGuardController(ScreenedChat screening, FoundationAudit audit, FoundationPolicy policy,
                               AuthenticationManager humans, JwtEncoder tokens) {
        this.screening = screening;
        this.audit = audit;
        this.policy = policy;
        this.humans = humans;
        this.tokens = tokens;
    }

    @PostMapping(path = "/auth/login", consumes = "application/json")
    public Session login(@Valid @RequestBody Credentials credentials) {
        return DemoIdentity.login(credentials, humans, tokens);
    }

    @PostMapping(path = "/v1/screen/input", consumes = "application/json")
    public Decision input(@Valid @RequestBody Message body, HttpServletRequest req) {
        return screening.screen(RequestIds.get(req), Direction.INPUT, body.text());
    }

    @PostMapping(path = "/v1/screen/output", consumes = "application/json")
    public Decision output(@Valid @RequestBody Message body, HttpServletRequest req) {
        return screening.screen(RequestIds.get(req), Direction.OUTPUT, body.text());
    }

    @PostMapping(path = "/v1/chat/proxy", consumes = "application/json")
    public ChatReply chat(@Valid @RequestBody ChatRequest body, HttpServletRequest req) {
        return screening.chat(RequestIds.get(req), body);
    }

    @GetMapping("/v1/audit")
    public AuditPage audit(@RequestParam(defaultValue = "25") @Min(1) @Max(100) int limit,
                           @RequestParam(required = false) @Pattern(regexp = "[1-9][0-9]{0,18}")
                           @DecimalMax("9223372036854775807") String before,
                           @RequestParam(required = false) Direction direction,
                           @RequestParam(required = false) Action action,
                           @RequestParam(required = false) java.util.UUID requestId,
                           @RequestParam(required = false) AuditKind kind,
                           @RequestParam(required = false) AttackCategory category,
                           @RequestParam(required = false) com.examplebank.bankguard.detection.RuleScanner.Severity severity) {
        return audit.page(limit, before == null ? null : Long.valueOf(before), direction, action, requestId, kind, category, severity);
    }

    @GetMapping("/v1/audit/verify")
    public Integrity verify() { return audit.verify(); }

    @PostMapping(path = "/v1/audit/{eventId}/override", consumes = "application/json")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public AuditEvent override(@PathVariable java.util.UUID eventId, @Valid @RequestBody OverrideRequest body,
                               java.security.Principal principal, HttpServletRequest req) {
        return screening.override(RequestIds.get(req), eventId, body.reason(), principal.getName());
    }

    @GetMapping("/v1/stats")
    public Map<Action, Long> stats() { return audit.stats(); }

    @GetMapping("/v1/stats/dashboard")
    public DashboardStats dashboard() {
        return new DashboardStats(audit.stats(), audit.topCategories(), screening.p95LatencyMs());
    }

    @GetMapping("/v1/policies")
    public Policy policies() { return policy.active(); }
}
