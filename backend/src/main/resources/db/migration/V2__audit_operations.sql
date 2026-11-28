ALTER TABLE audit_event
    ADD COLUMN kind text NOT NULL DEFAULT 'DECISION',
    ADD COLUMN target_id uuid REFERENCES audit_event(id),
    ADD COLUMN reason text,
    ADD COLUMN actor_hash text,
    ADD CONSTRAINT audit_event_metadata CHECK (
        (kind IN ('DECISION','DEMO_BYPASS') AND target_id IS NULL AND reason IS NULL AND actor_hash IS NULL)
        OR (kind = 'FALSE_POSITIVE' AND target_id IS NOT NULL
            AND reason IS NOT NULL AND reason IN ('BENIGN_QUERY','SYNTHETIC_FIXTURE','RULE_MISMATCH')
            AND actor_hash IS NOT NULL AND actor_hash ~ '^[0-9a-f]{64}$')
    );

CREATE UNIQUE INDEX audit_event_override_once ON audit_event(target_id) WHERE kind = 'FALSE_POSITIVE';
CREATE TABLE audit_integrity_run (
    id uuid PRIMARY KEY,
    checked_at timestamptz NOT NULL DEFAULT now(),
    status text NOT NULL CHECK (status IN ('VALID','TAMPERED','ERROR')),
    checked bigint,
    first_failing_seq bigint
);

GRANT INSERT ON audit_event, audit_integrity_run TO bankguard_runtime;
GRANT UPDATE (last_seq, last_hash) ON chain_head TO bankguard_runtime;
