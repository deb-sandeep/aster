CREATE TABLE app_user (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    login_name           VARCHAR(64) NOT NULL,
    display_name         VARCHAR(128) NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    gateway_role         VARCHAR(16) NOT NULL,
    enabled              BOOLEAN NOT NULL,
    must_change_password BOOLEAN NOT NULL,
    created_at           DATETIME(3) NOT NULL,
    last_login_at        DATETIME(3),
    UNIQUE KEY uk_user_login ( login_name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE app_user_role (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id  BIGINT NOT NULL,
    app_id   VARCHAR(64) NOT NULL,
    role     VARCHAR(64) NOT NULL,
    UNIQUE KEY uk_user_role ( user_id, app_id, role ),
    CONSTRAINT fk_role_user FOREIGN KEY ( user_id ) REFERENCES app_user ( id ) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE app_session (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    token_hash    CHAR(64) NOT NULL,
    user_id       BIGINT NOT NULL,
    device        VARCHAR(255) NOT NULL,
    address       VARCHAR(64) NOT NULL,
    created_at    DATETIME(3) NOT NULL,
    last_used_at  DATETIME(3) NOT NULL,
    UNIQUE KEY uk_session_token ( token_hash ),
    CONSTRAINT fk_session_user FOREIGN KEY ( user_id ) REFERENCES app_user ( id ) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- No foreign key: an entry outlives its user
CREATE TABLE audit_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    at          DATETIME(3) NOT NULL,
    user_id     BIGINT,
    login_name  VARCHAR(64),
    action      VARCHAR(32) NOT NULL,
    target      VARCHAR(128),
    result      VARCHAR(16) NOT NULL,
    detail      VARCHAR(512),
    KEY ix_audit_at ( at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
