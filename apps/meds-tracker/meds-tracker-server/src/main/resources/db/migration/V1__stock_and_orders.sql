-- Amounts are in the unit of the medicine: tablets, capsules, ml or puffs

CREATE TABLE person (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(60) NOT NULL,
    -- Removed, but older entries still name them
    archived_at  DATETIME(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE medicine (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(100) NOT NULL,
    strength     VARCHAR(40),
    form         VARCHAR(16) NOT NULL,
    pack_type    VARCHAR(16) NOT NULL,
    pack_size    DECIMAL(8,2) NOT NULL,
    composition  TEXT,
    purpose      TEXT,
    mechanism    TEXT,
    notes        TEXT,
    deleted_at   DATETIME(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE regimen (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id      BIGINT NOT NULL,
    medicine_id    BIGINT NOT NULL,
    morning        DECIMAL(8,2) NOT NULL,
    afternoon      DECIMAL(8,2) NOT NULL,
    evening        DECIMAL(8,2) NOT NULL,
    night          DECIMAL(8,2) NOT NULL,
    day_pattern    VARCHAR(16) NOT NULL,
    -- Such as MON,THU
    weekdays       VARCHAR(32),
    interval_days  INT,
    start_date     DATE NOT NULL,
    -- The last day. NULL if nobody knows it
    end_date       DATE,
    note           VARCHAR(500),
    KEY ix_regimen_person ( person_id ),
    KEY ix_regimen_medicine ( medicine_id ),
    CONSTRAINT fk_regimen_person FOREIGN KEY ( person_id ) REFERENCES person ( id ),
    CONSTRAINT fk_regimen_medicine FOREIGN KEY ( medicine_id ) REFERENCES medicine ( id )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE purchase_order (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    kind          VARCHAR(16) NOT NULL,
    -- The order day it belongs to
    order_date    DATE NOT NULL,
    covers_until  DATE NOT NULL,
    state         VARCHAR(16) NOT NULL,
    placed_on     DATE,
    expected_on   DATE,
    closed_on     DATE,
    KEY ix_order_state ( state ),
    KEY ix_order_date ( kind, order_date )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE purchase_item (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id         BIGINT NOT NULL,
    medicine_id      BIGINT NOT NULL,
    -- As they were, since packaging can change
    pack_type        VARCHAR(16) NOT NULL,
    pack_size        DECIMAL(8,2) NOT NULL,
    suggested_packs  INT NOT NULL,
    ordered_packs    INT NOT NULL,
    received_packs   INT,
    UNIQUE KEY uk_purchase_item ( order_id, medicine_id ),
    KEY ix_purchase_item_medicine ( medicine_id ),
    CONSTRAINT fk_item_order FOREIGN KEY ( order_id ) REFERENCES purchase_order ( id ) ON DELETE CASCADE,
    CONSTRAINT fk_item_medicine FOREIGN KEY ( medicine_id ) REFERENCES medicine ( id )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE stock_entry (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    medicine_id    BIGINT NOT NULL,
    entry_date     DATE NOT NULL,
    kind           VARCHAR(16) NOT NULL,
    -- What is there for a count, otherwise what was added or, below 0, removed
    amount         DECIMAL(8,2) NOT NULL,
    order_item_id  BIGINT,
    note           VARCHAR(500),
    created_at     DATETIME(3) NOT NULL,
    KEY ix_stock_entry ( medicine_id, entry_date ),
    CONSTRAINT fk_stock_medicine FOREIGN KEY ( medicine_id ) REFERENCES medicine ( id ) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- What was mailed, so that it isn't mailed again
CREATE TABLE sent_reminder (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    reminder_key  VARCHAR(100) NOT NULL,
    sent_on       DATE NOT NULL,
    UNIQUE KEY uk_sent_reminder ( reminder_key )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
