package com.examplebank.bankguard.api;

import com.examplebank.bankguard.policy.FoundationPolicy;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HealthController {
    private final JdbcClient jdbc;
    private final FoundationPolicy policy;

    HealthController(JdbcClient jdbc, FoundationPolicy policy) {
        this.jdbc = jdbc;
        this.policy = policy;
    }

    @GetMapping("/health")
    Map<String, String> health() {
        policy.snapshot();
        jdbc.sql("SELECT 1").query(Integer.class).single();
        return Map.of("status", "UP");
    }
}
