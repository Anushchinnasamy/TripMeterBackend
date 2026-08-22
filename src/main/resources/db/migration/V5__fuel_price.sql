-- A cache of the latest known state-level petrol price, kept so a rider can
-- get a sensible suggested price even when the live provider is unreachable
-- or unconfigured. One row per (state, effective_date); the most recent
-- effective_date for a state is always the current suggestion.
CREATE TABLE fuel_price (
    id              UUID PRIMARY KEY,
    state           VARCHAR(80) NOT NULL,
    price_per_litre NUMERIC(8, 2) NOT NULL,
    effective_date  DATE NOT NULL,
    source          VARCHAR(120) NOT NULL,
    fetched_at      TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_fuel_price_positive CHECK (price_per_litre > 0)
);
CREATE UNIQUE INDEX uq_fuel_price_state_date ON fuel_price (state, effective_date);
CREATE INDEX ix_fuel_price_state ON fuel_price (state);
