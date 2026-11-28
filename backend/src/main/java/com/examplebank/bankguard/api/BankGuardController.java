package com.examplebank.bankguard.api;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.audit.FoundationAudit;
import com.examplebank.bankguard.config.RequestIds;
import com.examplebank.bankguard.detection.ScreeningService;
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
    private final ScreeningService screening;
    private final FoundationAudit audit;
    private final FoundationPolicy policy;
    private final AuthenticationManager humans;
    private final JwtEncoder tokens;

    public BankGuardController(ScreeningService screening, FoundationAudit audit, FoundationPolicy policy,
                               AuthenticationManager humans, JwtEncoder tokens) {
        this.screening = screening;
        this.audit = audit;
        this.policy = policy;
        this.humans = humans;
        this.tokens = tokens;
    }

    @PostMapping("/auth/login")
    public Session login(@Valid @RequestBody Credentials credentials) {
        return DemoIdentity.login(credentials, humans, tokens);
    }

    @PostMapping("/v1/screen/input")
    public Decision input(@Valid @RequestBody Message body, HttpServletRequest req) {
        return screening.screen(RequestIds.get(req), Direction.INPUT, body.text());
    }

    @PostMapping("/v1/screen/output")
    public Decision output(@Valid @RequestBody Message body, HttpServletRequest req) {
        return screening.screen(RequestIds.get(req), Direction.OUTPUT, body.text());
    }

    @PostMapping("/v1/chat/proxy")
    public ChatReply chat(@Valid @RequestBody Message body, HttpServletRequest req) {
        return screening.chat(RequestIds.get(req), body.text());
    }

    @GetMapping("/v1/audit")
    public AuditPage audit(@RequestParam(defaultValue = "25") @Min(1) @Max(100) int limit,
                           @RequestParam(required = false) @Pattern(regexp = "[1-9][0-9]{0,18}")
                           @DecimalMax("9223372036854775807") String before) {
        return audit.page();
    }

    @GetMapping("/v1/audit/verify")
    public Integrity verify() { return audit.genesis(); }

    @GetMapping("/v1/stats")
    public Map<Action, Long> stats() { return audit.stats(); }

    @GetMapping("/v1/policies")
    public Policy policies() { return policy.active(); }
}
