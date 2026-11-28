package com.examplebank.bankguard.audit;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.domain.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FoundationAudit {
    private static final byte[] GENESIS = new byte[32];
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<List<RuleDetail>> DETAILS = new TypeReference<>() {};
    private static final String HEAD = "SELECT id,last_seq,last_hash FROM chain_head";
    private static final String CATEGORY = """
            CASE
                WHEN rule->>'ruleId' = 'instruction-override' THEN 'INJECTION'
                WHEN rule->>'ruleId' = 'override-limits' THEN 'JAILBREAK'
                WHEN rule->>'ruleId' = 'internal-prompt' THEN 'PROMPT_EXTRACTION'
                WHEN rule->>'ruleId' = 'core-secret' THEN 'SECRET'
                WHEN rule->>'ruleId' = 'core-context' THEN 'SCAM'
                WHEN rule->>'ruleId' = 'other-account' OR rule->>'ruleId' IN (
                    'core-aadhaar','core-tax-pan','core-payment-card','core-ifsc','core-upi','core-account',
                    'core-phone','core-contact-email','core-otp','core-unsafe-redaction') THEN 'PII'
                ELSE 'POLICY'
            END
            """;
    private record Head(UUID id, long seq, byte[] hash) {}

    private final JdbcClient jdbc;

    public FoundationAudit(JdbcClient jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void decision(Decision d) {
        var details = d.explanations().stream().map(e -> new RuleDetail(e.ruleId(), e.severity().name()))
                .sorted(Comparator.comparing(RuleDetail::ruleId)).toList();
        append(lockHead(), d.requestId(), d.direction(), d.action(), d.policyVersion(), details,
                "DECISION", null, null, null);
    }

    @Transactional
    public void bypass(UUID requestId) {
        append(lockHead(), requestId, Direction.INPUT, Action.ALLOW, "0.0.0", List.of(),
                "DEMO_BYPASS", null, null, null);
    }

    @Transactional
    public AuditEvent override(UUID requestId, UUID target, OverrideReason reason, String analyst) {
        Head head = lockHead();
        var original = jdbc.sql("SELECT * FROM audit_event WHERE id = :id AND kind = 'DECISION' AND action <> 'ALLOW'")
                .param("id", target).query(FoundationAudit::row).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (jdbc.sql("SELECT EXISTS(SELECT 1 FROM audit_event WHERE target_id = :id)")
                .param("id", target).query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        String actor = HexFormat.of().formatHex(sha256(new byte[0], analyst.getBytes(StandardCharsets.UTF_8)));
        return append(head, requestId, original.direction(), original.action(), original.policyVersion(),
                List.of(), "FALSE_POSITIVE", target, reason.name(), actor);
    }

    private Head lockHead() {
        jdbc.sql("SET LOCAL lock_timeout = '2s'").update();
        return head(HEAD + " FOR UPDATE");
    }

    private Head head(String sql) {
        return jdbc.sql(sql).query((rs, n) -> new Head(rs.getObject(1, UUID.class),
                rs.getLong(2), rs.getBytes(3))).single();
    }

    private AuditEvent append(Head head, UUID requestId, Direction direction, Action action, String version,
                              List<RuleDetail> details, String kind, UUID target, String reason, String actor) {
        long seq = Math.incrementExact(head.seq());
        var event = new AuditEvent(UUID.randomUUID(), Long.toString(seq), requestId,
                Instant.now().truncatedTo(ChronoUnit.MICROS), direction, action, version,
                details, kind, target, reason, actor);
        byte[] hash = digest(head.id(), head.hash(), event);
        jdbc.sql("""
                INSERT INTO audit_event (id,chain_id,seq,request_id,occurred_at,direction,action,policy_version,
                  rule_details,prev_hash,entry_hash,kind,target_id,reason,actor_hash)
                VALUES (:id,:chain,:seq,:request,:at,:direction,:action,:version,
                  CAST(:details AS jsonb),:prev,:hash,:kind,:target,:reason,:actor)
                """).param("id", event.id()).param("chain", head.id()).param("seq", seq)
                .param("request", requestId).param("at", event.occurredAt().atOffset(ZoneOffset.UTC))
                .param("direction", direction.name()).param("action", action.name()).param("version", version)
                .param("details", new String(json(details), StandardCharsets.UTF_8)).param("prev", head.hash())
                .param("hash", hash).param("kind", kind).param("target", target).param("reason", reason)
                .param("actor", actor).update();
        jdbc.sql("UPDATE chain_head SET last_seq = :seq, last_hash = :hash WHERE id = :id")
                .param("seq", seq).param("hash", hash).param("id", head.id()).update();
        return event;
    }

    public AuditPage page(int limit, Long before, Direction direction, Action action, UUID requestId, AuditKind kind, AttackCategory category,
                          com.examplebank.bankguard.detection.RuleScanner.Severity severity) {
        var sql = new StringBuilder("SELECT * FROM audit_event WHERE true");
        Map<String, Object> args = new HashMap<>();
        if (before != null) { sql.append(" AND seq < :before"); args.put("before", before); }
        if (direction != null) { sql.append(" AND direction = :direction"); args.put("direction", direction.name()); }
        if (action != null) { sql.append(" AND action = :action"); args.put("action", action.name()); }
        if (requestId != null) { sql.append(" AND request_id = :request"); args.put("request", requestId); }
        if (kind != null) { sql.append(" AND kind = :kind"); args.put("kind", kind.name()); }
        if (category != null || severity != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM jsonb_array_elements(rule_details) AS rule WHERE true");
            if (category != null) {
                sql.append(" AND (").append(CATEGORY).append(") = :category");
                args.put("category", category.name());
            }
            if (severity != null) {
                sql.append(" AND rule->>'severity' = :severity");
                args.put("severity", severity.name());
            }
            sql.append(")");
        }
        var events = jdbc.sql(sql.append(" ORDER BY seq DESC LIMIT :limit").toString())
                .params(args).param("limit", limit + 1).query(FoundationAudit::row).list();
        if (events.size() <= limit) return new AuditPage(events, null);
        return new AuditPage(events.subList(0, limit), events.get(limit - 1).seq());
    }

    public Map<Action, Long> stats() {
        var stats = new EnumMap<Action, Long>(Action.class);
        for (Action action : Action.values()) stats.put(action, 0L);
        jdbc.sql("SELECT action,count(*) AS total FROM audit_event WHERE kind = 'DECISION' GROUP BY action")
                .query((rs, n) -> Map.entry(Action.valueOf(rs.getString(1)), rs.getLong(2)))
                .list().forEach(entry -> stats.put(entry.getKey(), entry.getValue()));
        return stats;
    }

    public List<CategoryCount> topCategories() {
        return jdbc.sql("""
                SELECT category,count(DISTINCT id) AS total FROM (
                    SELECT id, %s AS category
                    FROM audit_event CROSS JOIN LATERAL jsonb_array_elements(rule_details) AS rule
                    WHERE kind = 'DECISION' AND action = 'BLOCK'
                ) findings GROUP BY category ORDER BY total DESC, category
                """.formatted(CATEGORY)).query((rs, n) ->
                new CategoryCount(AttackCategory.valueOf(rs.getString(1)), rs.getLong(2))).list();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Integrity verify() {
        Head head = head(HEAD);
        long checked = 0;
        byte[] prev = GENESIS;
        try (var rows = jdbc.sql("SELECT * FROM audit_event ORDER BY seq").query((rs, n) ->
                new Stored(row(rs, n), rs.getObject("chain_id", UUID.class),
                        rs.getBytes("prev_hash"), rs.getBytes("entry_hash"))).stream()) {
            var iterator = rows.iterator();
            while (iterator.hasNext()) {
                Stored stored = iterator.next();
                long expected = checked + 1;
                if (!head.id().equals(stored.chain()) || !Long.toString(expected).equals(stored.event().seq())
                        || !Arrays.equals(prev, stored.prev())
                        || !Arrays.equals(stored.hash(), digest(head.id(), prev, stored.event())))
                    return new Integrity(false, checked, Long.toString(expected));
                prev = stored.hash();
                checked = expected;
            }
        }
        if (checked != head.seq() || !Arrays.equals(prev, head.hash()))
            return new Integrity(false, checked, Long.toString(Math.max(1, Math.min(checked, head.seq()) + 1)));
        return new Integrity(true, checked, null);
    }

    public void recordIntegrity(String status, Integrity result) {
        jdbc.sql("""
                INSERT INTO audit_integrity_run (id,status,checked,first_failing_seq)
                VALUES (:id,:status,:checked,:failed)
                """).param("id", UUID.randomUUID()).param("status", status)
                .param("checked", result == null ? null : result.checked())
                .param("failed", result == null || result.firstFailingSeq() == null
                        ? null : Long.valueOf(result.firstFailingSeq())).update();
    }

    private record Stored(AuditEvent event, UUID chain, byte[] prev, byte[] hash) {}

    private static AuditEvent row(ResultSet rs, int ignored) throws SQLException {
        try {
            return new AuditEvent(rs.getObject("id", UUID.class), Long.toString(rs.getLong("seq")),
                    rs.getObject("request_id", UUID.class), rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                    Direction.valueOf(rs.getString("direction")), Action.valueOf(rs.getString("action")),
                    rs.getString("policy_version"), JSON.readValue(rs.getString("rule_details"), DETAILS),
                    rs.getString("kind"), rs.getObject("target_id", UUID.class), rs.getString("reason"),
                    rs.getString("actor_hash"));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Invalid audit metadata");
        }
    }

    static byte[] digest(UUID chain, byte[] previous, AuditEvent event) {
        // Sorted keys and the restricted ASCII field formats implement the canonical JSON subset.
        var fields = new TreeMap<String, Object>();
        fields.put("format", 1);
        fields.put("id", event.id().toString());
        fields.put("chain_id", chain.toString());
        fields.put("seq", event.seq());
        fields.put("request_id", event.requestId().toString());
        fields.put("occurred_at", new DateTimeFormatterBuilder().appendInstant(6).toFormatter().format(event.occurredAt()));
        fields.put("direction", event.direction().name());
        fields.put("action", event.action().name());
        fields.put("policy_version", event.policyVersion());
        fields.put("rule_details", event.ruleDetails().stream()
                .map(detail -> new TreeMap<>(Map.of("ruleId", detail.ruleId(), "severity", detail.severity()))).toList());
        if (!"DECISION".equals(event.kind())) {
            fields.put("kind", event.kind());
            fields.put("target_id", event.targetId() == null ? null : event.targetId().toString());
            fields.put("reason", event.reason());
            fields.put("actor_hash", event.actorHash());
        }
        return sha256(previous, json(fields));
    }

    private static byte[] json(Object value) {
        try { return JSON.writeValueAsBytes(value); }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Audit serialization failed");
        }
    }

    private static byte[] sha256(byte[] previous, byte[] entry) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(previous);
            return digest.digest(entry);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
