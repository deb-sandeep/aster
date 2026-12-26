-- What lists and searches need. The complete mails are files
CREATE TABLE mail (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    sender_kind      VARCHAR(16) NOT NULL,
    sender           VARCHAR(64) NOT NULL,
    -- The sender's own ID, so that the same mail isn't sent twice
    sender_mail_id   VARCHAR(100) COLLATE utf8mb4_bin,
    subject          VARCHAR(200) NOT NULL,
    recipient        VARCHAR(255),
    size_bytes       BIGINT NOT NULL,
    attachments      INT NOT NULL,
    folder           VARCHAR(16) NOT NULL,
    state            VARCHAR(16) NOT NULL,
    attempts         INT NOT NULL,
    next_attempt_at  DATETIME(3),
    last_error       VARCHAR(1000),
    resend_of        BIGINT,
    created_at       DATETIME(3) NOT NULL,
    sent_at          DATETIME(3),
    UNIQUE KEY uk_mail_sender ( sender_kind, sender, sender_mail_id ),
    KEY ix_mail_state ( state, next_attempt_at ),
    KEY ix_mail_created ( created_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE mail_key (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(64) NOT NULL,
    key_hash      CHAR(64) NOT NULL,
    created_at    DATETIME(3) NOT NULL,
    last_used_at  DATETIME(3),
    revoked_at    DATETIME(3),
    UNIQUE KEY uk_mail_key_name ( name ),
    UNIQUE KEY uk_mail_key_hash ( key_hash )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- One row, with the ID 1. None until it is set up
CREATE TABLE mail_setting (
    id                  BIGINT PRIMARY KEY,
    enabled             BOOLEAN NOT NULL,
    host                VARCHAR(255) NOT NULL,
    port                INT NOT NULL,
    security            VARCHAR(16) NOT NULL,
    username            VARCHAR(255) NOT NULL,
    password_encrypted  VARCHAR(1000),
    from_address        VARCHAR(255),
    from_name           VARCHAR(100),
    recipient           VARCHAR(255) NOT NULL,
    public_url          VARCHAR(255),
    alerts_enabled      BOOLEAN NOT NULL,
    keep_days           INT NOT NULL,
    updated_at          DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
