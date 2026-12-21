CREATE TABLE audit_log (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    event_type VARCHAR(10) NOT NULL CHECK (event_type IN ('CREATE', 'UPDATE', 'DELETE')),
    entity_type VARCHAR(10) NOT NULL CHECK (entity_type IN ('CATEGORY', 'PRODUCT')),
    entity_id BIGINT NOT NULL CHECK (entity_id > 0),
    old_values JSONB,
    new_values JSONB,
    occurred_at TIMESTAMPTZ NOT NULL,
    CHECK (
        (event_type = 'CREATE' AND old_values IS NULL AND new_values IS NOT NULL) OR
        (event_type = 'UPDATE' AND old_values IS NOT NULL AND new_values IS NOT NULL) OR
        (event_type = 'DELETE' AND old_values IS NOT NULL AND new_values IS NULL)
    )
);
