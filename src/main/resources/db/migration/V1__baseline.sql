-- Trip Meter baseline schema.
-- Money: NUMERIC(12,2). Distance: NUMERIC(10,2). Litres/kWh: NUMERIC(8,3). Percent: NUMERIC(6,2).
-- All timestamps are TIMESTAMPTZ. Day/month boundaries resolve in Asia/Kolkata at query time, never here.
-- Encrypted columns (AES-256-GCM via EncryptedStringConverter) are plain TEXT - ciphertext is base64.

-- ============================================================ rider
CREATE TABLE rider (
    id            UUID PRIMARY KEY,
    email         VARCHAR(320) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name  VARCHAR(120) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL,
    deleted_at    TIMESTAMPTZ,
    version       BIGINT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX uq_rider_email ON rider (email);

-- ============================================================ rider_profile (1:1 with rider)
CREATE TABLE rider_profile (
    rider_id                   UUID PRIMARY KEY REFERENCES rider (id),
    full_name                  VARCHAR(120),
    recovery_phone             TEXT,
    recovery_phone_masked      VARCHAR(32),
    recovery_phone_verified_at TIMESTAMPTZ,
    date_of_birth               DATE,
    city                        VARCHAR(80),
    state                       VARCHAR(80),
    pincode                     VARCHAR(10),
    licence_number              TEXT,
    licence_number_masked       VARCHAR(64),
    licence_expiry               DATE,
    blood_group                  VARCHAR(5),
    preferred_language           VARCHAR(2) NOT NULL DEFAULT 'en',
    monthly_income_goal          NUMERIC(12, 2),
    avatar_key                   VARCHAR(255),
    created_at                   TIMESTAMPTZ NOT NULL,
    updated_at                   TIMESTAMPTZ NOT NULL,
    version                      BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_rider_profile_language CHECK (preferred_language IN ('en', 'ta', 'hi'))
);

-- ============================================================ emergency_contact
CREATE TABLE emergency_contact (
    id           UUID PRIMARY KEY,
    rider_id     UUID NOT NULL REFERENCES rider (id),
    name         VARCHAR(120) NOT NULL,
    relation     VARCHAR(40) NOT NULL,
    phone        TEXT NOT NULL,
    phone_masked VARCHAR(32) NOT NULL,
    is_primary   BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    version      BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_emergency_contact_rider ON emergency_contact (rider_id);
-- at most one primary contact per rider
CREATE UNIQUE INDEX uq_emergency_contact_primary ON emergency_contact (rider_id) WHERE is_primary;

-- ============================================================ vehicle
CREATE TABLE vehicle (
    id                    UUID PRIMARY KEY,
    rider_id              UUID NOT NULL REFERENCES rider (id),
    nickname              VARCHAR(80) NOT NULL,
    make                  VARCHAR(80) NOT NULL,
    model                 VARCHAR(80) NOT NULL,
    type                  VARCHAR(10) NOT NULL,
    registration_no       TEXT NOT NULL,
    registration_no_masked VARCHAR(32) NOT NULL,
    purchase_price         NUMERIC(12, 2),
    purchase_date           DATE,
    tank_capacity_l          NUMERIC(8, 3),
    battery_kwh              NUMERIC(8, 3),
    current_odometer         NUMERIC(10, 2) NOT NULL DEFAULT 0,
    service_interval_km      NUMERIC(10, 2),
    last_service_odometer    NUMERIC(10, 2),
    last_service_date         DATE,
    is_active                 BOOLEAN NOT NULL DEFAULT TRUE,
    is_archived                BOOLEAN NOT NULL DEFAULT FALSE,
    created_at                 TIMESTAMPTZ NOT NULL,
    updated_at                 TIMESTAMPTZ NOT NULL,
    version                    BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_vehicle_type CHECK (type IN ('PETROL', 'EV')),
    CONSTRAINT chk_vehicle_type_fields CHECK (
        (type = 'PETROL' AND tank_capacity_l IS NOT NULL AND battery_kwh IS NULL) OR
        (type = 'EV' AND battery_kwh IS NOT NULL AND tank_capacity_l IS NULL)
    )
);
CREATE INDEX ix_vehicle_rider ON vehicle (rider_id);

-- ============================================================ rider_document
CREATE TABLE rider_document (
    id               UUID PRIMARY KEY,
    rider_id         UUID NOT NULL REFERENCES rider (id),
    vehicle_id       UUID REFERENCES vehicle (id),
    doc_type         VARCHAR(20) NOT NULL,
    title            VARCHAR(120) NOT NULL,
    storage_key      TEXT NOT NULL,
    file_size        BIGINT NOT NULL,
    mime_type        VARCHAR(60) NOT NULL,
    issue_date       DATE,
    expiry_date      DATE,
    reminder_sent_at TIMESTAMPTZ,
    uploaded_at      TIMESTAMPTZ NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    updated_at       TIMESTAMPTZ NOT NULL,
    version          BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_rider_document_type CHECK (doc_type IN
        ('DRIVING_LICENCE', 'RC', 'INSURANCE', 'PUC', 'FITNESS', 'PERMIT', 'AADHAAR_MASKED', 'PAN', 'BANK_PROOF', 'OTHER'))
);
CREATE INDEX ix_rider_document_rider ON rider_document (rider_id);
CREATE INDEX ix_rider_document_expiry ON rider_document (expiry_date) WHERE expiry_date IS NOT NULL;
-- one instance per (rider, vehicle, type) for single-instance doc types; OTHER may repeat freely.
-- NULL vehicle_id is coalesced to a sentinel so uniqueness still applies to rider-level documents.
CREATE UNIQUE INDEX uq_rider_document_single_instance ON rider_document (
    rider_id, COALESCE(vehicle_id, '00000000-0000-0000-0000-000000000000'), doc_type
) WHERE doc_type <> 'OTHER';

-- ============================================================ loan
CREATE TABLE loan (
    id                     UUID PRIMARY KEY,
    rider_id               UUID NOT NULL REFERENCES rider (id),
    vehicle_id             UUID REFERENCES vehicle (id),
    lender_name             VARCHAR(120) NOT NULL,
    account_number           TEXT NOT NULL,
    account_number_masked     VARCHAR(32) NOT NULL,
    principal                 NUMERIC(12, 2) NOT NULL,
    annual_interest_rate       NUMERIC(6, 2) NOT NULL,
    tenure_months               INTEGER NOT NULL,
    first_emi_date               DATE NOT NULL,
    emi_amount                   NUMERIC(12, 2),
    is_active                     BOOLEAN NOT NULL DEFAULT TRUE,
    closed_at                     TIMESTAMPTZ,
    created_at                    TIMESTAMPTZ NOT NULL,
    updated_at                    TIMESTAMPTZ NOT NULL,
    version                       BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_loan_tenure CHECK (tenure_months > 0),
    CONSTRAINT chk_loan_rate CHECK (annual_interest_rate >= 0)
);
CREATE INDEX ix_loan_rider ON loan (rider_id);

-- ============================================================ emi_payment
CREATE TABLE emi_payment (
    id                   UUID PRIMARY KEY,
    loan_id              UUID NOT NULL REFERENCES loan (id),
    installment_no       INTEGER NOT NULL,
    due_date             DATE NOT NULL,
    emi_amount           NUMERIC(12, 2) NOT NULL,
    principal_component  NUMERIC(12, 2) NOT NULL,
    interest_component   NUMERIC(12, 2) NOT NULL,
    outstanding_after    NUMERIC(12, 2) NOT NULL,
    status               VARCHAR(10) NOT NULL,
    paid_at              TIMESTAMPTZ,
    paid_amount          NUMERIC(12, 2),
    created_at           TIMESTAMPTZ NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL,
    version              BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_emi_payment_status CHECK (status IN ('DUE', 'PAID', 'LATE', 'PREPAID'))
);
CREATE UNIQUE INDEX uq_emi_payment_installment ON emi_payment (loan_id, installment_no);

-- ============================================================ platform
CREATE TABLE platform (
    id           UUID PRIMARY KEY,
    code         VARCHAR(40) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    is_system    BOOLEAN NOT NULL DEFAULT FALSE,
    rider_id     UUID REFERENCES rider (id),
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    version      BIGINT NOT NULL DEFAULT 0
);
-- system platforms (rider_id IS NULL) have a globally unique code
CREATE UNIQUE INDEX uq_platform_system_code ON platform (code) WHERE rider_id IS NULL;
-- custom platforms have a code unique per rider
CREATE UNIQUE INDEX uq_platform_rider_code ON platform (rider_id, code) WHERE rider_id IS NOT NULL;

-- ============================================================ shift
CREATE TABLE shift (
    id              UUID PRIMARY KEY,
    rider_id        UUID NOT NULL REFERENCES rider (id),
    vehicle_id      UUID NOT NULL REFERENCES vehicle (id),
    platform_id     UUID NOT NULL REFERENCES platform (id),
    started_at      TIMESTAMPTZ NOT NULL,
    ended_at        TIMESTAMPTZ NOT NULL,
    gross_earnings  NUMERIC(12, 2) NOT NULL,
    tips            NUMERIC(12, 2) NOT NULL DEFAULT 0,
    orders_count    INTEGER NOT NULL DEFAULT 0,
    start_odometer  NUMERIC(10, 2) NOT NULL,
    end_odometer    NUMERIC(10, 2) NOT NULL,
    notes           VARCHAR(500),
    client_uuid     UUID NOT NULL,
    superseded_by   UUID REFERENCES shift (id),
    deleted_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_shift_odometer CHECK (end_odometer >= start_odometer),
    CONSTRAINT chk_shift_time CHECK (ended_at > started_at),
    CONSTRAINT chk_shift_gross CHECK (gross_earnings >= 0)
);
CREATE UNIQUE INDEX uq_shift_rider_client_uuid ON shift (rider_id, client_uuid);
CREATE INDEX ix_shift_rider_started ON shift (rider_id, started_at DESC);
CREATE INDEX ix_shift_vehicle ON shift (vehicle_id);

-- ============================================================ fuel_entry
CREATE TABLE fuel_entry (
    id              UUID PRIMARY KEY,
    rider_id        UUID NOT NULL REFERENCES rider (id),
    vehicle_id      UUID NOT NULL REFERENCES vehicle (id),
    filled_at       TIMESTAMPTZ NOT NULL,
    odometer        NUMERIC(10, 2) NOT NULL,
    litres          NUMERIC(8, 3) NOT NULL,
    price_per_litre NUMERIC(12, 2) NOT NULL,
    total_amount    NUMERIC(12, 2) NOT NULL,
    is_tank_full    BOOLEAN NOT NULL,
    station_name    VARCHAR(120),
    client_uuid     UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_fuel_litres CHECK (litres > 0)
);
CREATE UNIQUE INDEX uq_fuel_entry_rider_client_uuid ON fuel_entry (rider_id, client_uuid);
CREATE INDEX ix_fuel_entry_vehicle_filled ON fuel_entry (vehicle_id, filled_at);

-- ============================================================ charge_entry
CREATE TABLE charge_entry (
    id              UUID PRIMARY KEY,
    rider_id        UUID NOT NULL REFERENCES rider (id),
    vehicle_id      UUID NOT NULL REFERENCES vehicle (id),
    charged_at      TIMESTAMPTZ NOT NULL,
    odometer        NUMERIC(10, 2) NOT NULL,
    units_kwh       NUMERIC(8, 3) NOT NULL,
    tariff_per_unit NUMERIC(12, 2) NOT NULL,
    soc_before_pct  NUMERIC(6, 2) NOT NULL,
    soc_after_pct   NUMERIC(6, 2) NOT NULL,
    source          VARCHAR(10) NOT NULL,
    client_uuid     UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_charge_soc_progress CHECK (soc_after_pct > soc_before_pct),
    CONSTRAINT chk_charge_soc_range CHECK (soc_before_pct >= 0 AND soc_after_pct <= 100),
    CONSTRAINT chk_charge_source CHECK (source IN ('HOME', 'PUBLIC', 'SWAP'))
);
CREATE UNIQUE INDEX uq_charge_entry_rider_client_uuid ON charge_entry (rider_id, client_uuid);
CREATE INDEX ix_charge_entry_vehicle_charged ON charge_entry (vehicle_id, charged_at);

-- ============================================================ expense
CREATE TABLE expense (
    id           UUID PRIMARY KEY,
    rider_id     UUID NOT NULL REFERENCES rider (id),
    vehicle_id   UUID REFERENCES vehicle (id),
    category     VARCHAR(20) NOT NULL,
    amount       NUMERIC(12, 2) NOT NULL,
    incurred_at  TIMESTAMPTZ NOT NULL,
    description  VARCHAR(500),
    odometer     NUMERIC(10, 2),
    client_uuid  UUID NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    version      BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_expense_amount CHECK (amount >= 0),
    CONSTRAINT chk_expense_category CHECK (category IN
        ('MAINTENANCE', 'TYRE', 'SERVICE', 'INSURANCE', 'EMI', 'PHONE_DATA', 'FINE', 'PARKING', 'GEAR', 'OTHER'))
);
CREATE UNIQUE INDEX uq_expense_rider_client_uuid ON expense (rider_id, client_uuid);
CREATE INDEX ix_expense_rider_incurred ON expense (rider_id, incurred_at);
CREATE INDEX ix_expense_vehicle ON expense (vehicle_id);

-- ============================================================ recurring_expense
CREATE TABLE recurring_expense (
    id         UUID PRIMARY KEY,
    rider_id   UUID NOT NULL REFERENCES rider (id),
    vehicle_id UUID REFERENCES vehicle (id),
    category   VARCHAR(20) NOT NULL,
    amount     NUMERIC(12, 2) NOT NULL,
    period     VARCHAR(10) NOT NULL,
    start_date DATE NOT NULL,
    end_date   DATE,
    is_active  BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version    BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_recurring_expense_amount CHECK (amount >= 0),
    CONSTRAINT chk_recurring_expense_period CHECK (period IN ('MONTHLY', 'WEEKLY')),
    CONSTRAINT chk_recurring_expense_category CHECK (category IN
        ('MAINTENANCE', 'TYRE', 'SERVICE', 'INSURANCE', 'EMI', 'PHONE_DATA', 'FINE', 'PARKING', 'GEAR', 'OTHER'))
);
CREATE INDEX ix_recurring_expense_rider ON recurring_expense (rider_id) WHERE is_active;

-- ============================================================ monthly_entry
CREATE TABLE monthly_entry (
    id              UUID PRIMARY KEY,
    rider_id        UUID NOT NULL REFERENCES rider (id),
    year_month      DATE NOT NULL,
    source          VARCHAR(10) NOT NULL,
    gross_earnings  NUMERIC(12, 2) NOT NULL,
    total_expenses  NUMERIC(12, 2) NOT NULL,
    net_earnings    NUMERIC(12, 2) NOT NULL,
    working_days    INTEGER NOT NULL DEFAULT 0,
    total_km        NUMERIC(10, 2) NOT NULL DEFAULT 0,
    total_hours     NUMERIC(8, 2) NOT NULL DEFAULT 0,
    note            VARCHAR(500),
    client_uuid     UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    version         BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_monthly_entry_source CHECK (source IN ('MANUAL', 'DERIVED'))
);
CREATE UNIQUE INDEX uq_monthly_entry_rider_client_uuid ON monthly_entry (rider_id, client_uuid);
CREATE UNIQUE INDEX uq_monthly_entry_rider_month_source ON monthly_entry (rider_id, year_month, source);
CREATE INDEX ix_monthly_entry_rider_month ON monthly_entry (rider_id, year_month);

-- ============================================================ daily_summary
CREATE TABLE daily_summary (
    rider_id             UUID NOT NULL REFERENCES rider (id),
    summary_date         DATE NOT NULL,
    vehicle_id           UUID NOT NULL REFERENCES vehicle (id),
    gross                NUMERIC(12, 2) NOT NULL DEFAULT 0,
    tips                 NUMERIC(12, 2) NOT NULL DEFAULT 0,
    variable_cost        NUMERIC(12, 2) NOT NULL DEFAULT 0,
    fixed_cost_allocated NUMERIC(12, 2) NOT NULL DEFAULT 0,
    net                  NUMERIC(12, 2) NOT NULL DEFAULT 0,
    distance_km          NUMERIC(10, 2) NOT NULL DEFAULT 0,
    hours                NUMERIC(8, 2) NOT NULL DEFAULT 0,
    orders_count         INTEGER NOT NULL DEFAULT 0,
    net_per_hour         NUMERIC(12, 2),
    cost_per_km          NUMERIC(12, 2),
    computed_at          TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (rider_id, summary_date, vehicle_id)
);
CREATE INDEX ix_daily_summary_rider_date ON daily_summary (rider_id, summary_date);

-- ============================================================ city_benchmark
CREATE TABLE city_benchmark (
    id               UUID PRIMARY KEY,
    city             VARCHAR(80) NOT NULL,
    platform_id      UUID NOT NULL REFERENCES platform (id),
    period_start     DATE NOT NULL,
    period_end       DATE NOT NULL,
    granularity      VARCHAR(10) NOT NULL,
    p25_net_per_hour NUMERIC(12, 2) NOT NULL,
    p50_net_per_hour NUMERIC(12, 2) NOT NULL,
    p75_net_per_hour NUMERIC(12, 2) NOT NULL,
    rider_count      INTEGER NOT NULL,
    computed_at      TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_city_benchmark_rider_count CHECK (rider_count >= 0)
);
CREATE UNIQUE INDEX uq_city_benchmark_bucket ON city_benchmark (city, platform_id, period_start, period_end, granularity);

-- ============================================================ outbox
CREATE TABLE outbox (
    id              UUID PRIMARY KEY,
    aggregate_type  VARCHAR(60) NOT NULL,
    aggregate_id    UUID NOT NULL,
    event_type      VARCHAR(60) NOT NULL,
    payload         JSONB NOT NULL,
    attempts        INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL,
    processed_at    TIMESTAMPTZ,
    dead_lettered_at TIMESTAMPTZ
);
CREATE INDEX ix_outbox_unprocessed ON outbox (created_at) WHERE processed_at IS NULL AND dead_lettered_at IS NULL;

-- ============================================================ sensitive_access_audit
CREATE TABLE sensitive_access_audit (
    id          UUID PRIMARY KEY,
    rider_id    UUID NOT NULL REFERENCES rider (id),
    field_name  VARCHAR(60) NOT NULL,
    accessed_at TIMESTAMPTZ NOT NULL,
    ip_hash     VARCHAR(128) NOT NULL
);
CREATE INDEX ix_sensitive_access_audit_rider ON sensitive_access_audit (rider_id, accessed_at DESC);
