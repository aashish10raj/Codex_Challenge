package com.examplebank.bankguard.audit;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.domain.Action;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FoundationAudit {
    private final JdbcClient jdbc;
    public FoundationAudit(JdbcClient jdbc) { this.jdbc = jdbc; }

    // The foundation has no writer. Never certify or hide a populated chain.
    public Integrity genesis() {
        boolean empty = jdbc.sql("""
                SELECT last_seq = 0 AND last_hash = decode(repeat('00', 32), 'hex')
                       AND NOT EXISTS (SELECT FROM audit_event)
                FROM chain_head
                """).query(Boolean.class).single();
        if (!empty) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        return new Integrity(true, 0, null);
    }

    public AuditPage page() {
        genesis();
        return new AuditPage(List.of(), null);
    }

    public Map<Action, Long> stats() {
        genesis();
        return Map.of(Action.ALLOW, 0L, Action.WARN, 0L, Action.REDACT, 0L, Action.BLOCK, 0L);
    }
}
