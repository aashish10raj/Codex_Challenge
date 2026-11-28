CREATE TABLE chain_head (
    id uuid PRIMARY KEY,
    singleton boolean NOT NULL UNIQUE DEFAULT true CHECK (singleton),
    last_seq bigint NOT NULL CHECK (last_seq >= 0),
    last_hash bytea NOT NULL CHECK (octet_length(last_hash) = 32)
);

INSERT INTO chain_head (id, last_seq, last_hash)
VALUES (gen_random_uuid(), 0, decode(repeat('00', 32), 'hex'));

CREATE FUNCTION valid_rule_details(details jsonb) RETURNS boolean
LANGUAGE plpgsql IMMUTABLE STRICT AS $$
DECLARE
    item jsonb;
    previous_id text := '';
BEGIN
    IF jsonb_typeof(details) <> 'array' THEN RETURN false; END IF;
    IF jsonb_array_length(details) > 256 THEN RETURN false; END IF;
    FOR item IN SELECT value FROM jsonb_array_elements(details) LOOP
        IF jsonb_typeof(item) <> 'object' OR NOT (item ?& ARRAY['ruleId','severity'])
            OR item - 'ruleId' - 'severity' <> '{}'::jsonb
            OR jsonb_typeof(item->'ruleId') <> 'string'
            OR jsonb_typeof(item->'severity') <> 'string'
            OR (item->>'ruleId') !~ '^[a-z][a-z0-9-]{0,47}$'
            OR (item->>'ruleId') COLLATE "C" <= previous_id COLLATE "C"
            OR (item->>'severity') NOT IN ('LOW','MEDIUM','HIGH','CRITICAL')
        THEN RETURN false; END IF;
        previous_id := item->>'ruleId';
    END LOOP;
    RETURN true;
END;
$$;

CREATE TABLE audit_event (
    id uuid PRIMARY KEY,
    chain_id uuid NOT NULL REFERENCES chain_head(id),
    seq bigint NOT NULL CHECK (seq > 0),
    request_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    direction text NOT NULL CHECK (direction IN ('INPUT','OUTPUT')),
    action text NOT NULL CHECK (action IN ('ALLOW','WARN','REDACT','BLOCK')),
    policy_version varchar(32) NOT NULL CHECK (policy_version ~ '^[0-9]+\.[0-9]+\.[0-9]+$'),
    rule_details jsonb NOT NULL CHECK (valid_rule_details(rule_details)),
    prev_hash bytea NOT NULL CHECK (octet_length(prev_hash) = 32),
    entry_hash bytea NOT NULL CHECK (octet_length(entry_hash) = 32),
    UNIQUE (chain_id, seq)
);

CREATE INDEX audit_event_request_id_idx ON audit_event (request_id);
GRANT USAGE ON SCHEMA public TO bankguard_runtime;
GRANT SELECT ON chain_head, audit_event TO bankguard_runtime;
