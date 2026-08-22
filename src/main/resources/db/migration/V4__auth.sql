-- Refresh tokens: the raw token value is never stored, only a SHA-256 hex
-- digest (64 chars). Rotated on every use - rotated_from links a new row
-- back to the token it replaced, forming an audit chain.
CREATE TABLE refresh_token (
    id            UUID PRIMARY KEY,
    rider_id      UUID NOT NULL REFERENCES rider (id),
    token_hash    VARCHAR(64) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    expires_at    TIMESTAMPTZ NOT NULL,
    revoked_at    TIMESTAMPTZ,
    rotated_from  UUID REFERENCES refresh_token (id)
);
CREATE UNIQUE INDEX uq_refresh_token_hash ON refresh_token (token_hash);
CREATE INDEX ix_refresh_token_rider ON refresh_token (rider_id);
