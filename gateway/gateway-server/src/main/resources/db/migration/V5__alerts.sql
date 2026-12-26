CREATE TABLE alert (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    app_id       VARCHAR(64) NOT NULL,
    platform     BOOLEAN NOT NULL,
    alert_key    VARCHAR(100) NOT NULL,
    severity     VARCHAR(16) NOT NULL,
    title        VARCHAR(200) NOT NULL,
    detail       TEXT,
    link         VARCHAR(512),
    role         VARCHAR(64),
    raised_at    DATETIME(3) NOT NULL,
    last_at      DATETIME(3) NOT NULL,
    occurrences  INT NOT NULL,
    resolved_at  DATETIME(3),
    mailed_at    DATETIME(3),
    KEY ix_alert_key ( app_id, alert_key ),
    KEY ix_alert_last ( last_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- What a user has done with an alert. No foreign key to the user: the development login has none
CREATE TABLE alert_user (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    alert_id  BIGINT NOT NULL,
    user_id   BIGINT NOT NULL,
    read_at   DATETIME(3),
    pinned    BOOLEAN NOT NULL,
    UNIQUE KEY uk_alert_user ( alert_id, user_id ),
    CONSTRAINT fk_alert_user FOREIGN KEY ( alert_id ) REFERENCES alert ( id ) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
