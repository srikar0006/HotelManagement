-- Hotel Management System schema (H2). Money is always stored as BIGINT paise, never as a decimal.
-- Every statement is safe to run again (IF NOT EXISTS), so the app can run this on every start.

CREATE TABLE IF NOT EXISTS rooms (
    id          VARCHAR(64)  PRIMARY KEY,
    room_number INT          NOT NULL UNIQUE,          -- Invariant: room numbers are unique
    room_type   VARCHAR(16)  NOT NULL,
    status      VARCHAR(16)  NOT NULL,
    amenities   VARCHAR(255) NOT NULL,                 -- comma-separated, e.g. 'WIFI,TV'
    CONSTRAINT chk_room_number CHECK (room_number BETWEEN 100 AND 999)
);

CREATE TABLE IF NOT EXISTS maintenance_blocks (
    room_id    VARCHAR(64)  NOT NULL REFERENCES rooms (id),
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    reason     VARCHAR(255) NOT NULL,
    CONSTRAINT chk_block_dates CHECK (end_date > start_date)
);

CREATE TABLE IF NOT EXISTS guests (
    id               VARCHAR(64)  PRIMARY KEY,
    name             VARCHAR(200) NOT NULL,
    email            VARCHAR(200) NOT NULL UNIQUE,
    phone            VARCHAR(20)  NOT NULL,
    date_of_birth    DATE         NOT NULL,
    id_proof_type    VARCHAR(20)  NOT NULL,
    id_proof_number  VARCHAR(40)  NOT NULL,
    registered_on    DATE         NOT NULL,
    tier             VARCHAR(16)  NOT NULL,
    blacklisted      BOOLEAN      NOT NULL,
    blacklist_reason VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS bookings (
    id                  VARCHAR(64)  PRIMARY KEY,
    guest_id            VARCHAR(64)  NOT NULL REFERENCES guests (id),
    room_id             VARCHAR(64)  NOT NULL REFERENCES rooms (id),
    room_number         INT          NOT NULL,
    room_type           VARCHAR(16)  NOT NULL,
    adults              INT          NOT NULL,
    child_ages          VARCHAR(100) NOT NULL,         -- comma-separated ages, '' if none
    extra_bed           BOOLEAN      NOT NULL,
    check_in            DATE         NOT NULL,
    check_out           DATE         NOT NULL,
    rate_plan           VARCHAR(20)  NOT NULL,
    room_charge_paise   BIGINT       NOT NULL,
    tax_paise           BIGINT       NOT NULL,
    status              VARCHAR(16)  NOT NULL,
    hold_start          TIMESTAMP WITH TIME ZONE NOT NULL,
    hold_end            TIMESTAMP WITH TIME ZONE NOT NULL,
    hold_released       BOOLEAN      NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    cancellation_reason VARCHAR(500),
    version             BIGINT       NOT NULL,         -- optimistic locking
    CONSTRAINT chk_stay CHECK (check_out > check_in),
    CONSTRAINT chk_money CHECK (room_charge_paise >= 0 AND tax_paise >= 0)
);

CREATE INDEX IF NOT EXISTS idx_bookings_dates ON bookings (check_in, check_out);
CREATE INDEX IF NOT EXISTS idx_bookings_status ON bookings (status);

-- Transactional outbox: events are written here in the SAME transaction as the booking change,
-- and OutboxPublisherJob delivers them afterwards. So an event is never lost and never sent
-- for a change that was rolled back.
CREATE TABLE IF NOT EXISTS outbox (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type   VARCHAR(50)   NOT NULL,
    payload      VARCHAR(4000) NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE
);
