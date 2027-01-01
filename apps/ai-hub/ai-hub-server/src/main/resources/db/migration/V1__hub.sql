CREATE TABLE client_app (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(64) NOT NULL,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    -- LOCAL, FREE and PAID, separated by commas
    tiers           VARCHAR(32) NOT NULL,
    -- JSON list of model names. Null for all of its tiers
    allowed_models  LONGTEXT,
    daily_budget    DECIMAL(10,4) NOT NULL DEFAULT 0,
    monthly_budget  DECIMAL(10,4) NOT NULL DEFAULT 0,
    may_pin         BOOLEAN NOT NULL DEFAULT FALSE,
    https_only      BOOLEAN NOT NULL DEFAULT FALSE,
    max_waiting     INT NOT NULL DEFAULT 500,
    created_at      DATETIME(3) NOT NULL,
    CONSTRAINT uk_client_app_name UNIQUE ( name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE client_key (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    app_id          BIGINT NOT NULL,
    key_hash        CHAR(64) NOT NULL,
    created_at      DATETIME(3) NOT NULL,
    last_used_at    DATETIME(3),
    revoked_at      DATETIME(3),
    CONSTRAINT uk_client_key_hash UNIQUE ( key_hash ),
    CONSTRAINT fk_client_key_app FOREIGN KEY ( app_id ) REFERENCES client_app ( id )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- The key of a gateway isn't in its versions, so that restoring one never brings back an old key
CREATE TABLE gateway_secret (
    gateway         VARCHAR(64) PRIMARY KEY,
    secret          VARCHAR(1024) NOT NULL,
    updated_at      DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- The latest version of a scope is in force. app_id is 0 for the central configuration
CREATE TABLE setup_version (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    app_id          BIGINT NOT NULL,
    content         LONGTEXT NOT NULL,
    created_by      VARCHAR(64) NOT NULL,
    created_at      DATETIME(3) NOT NULL,
    note            VARCHAR(255),
    KEY ix_setup_version_app ( app_id, id )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE ai_job (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    app_id              BIGINT NOT NULL,
    app_name            VARCHAR(64) NOT NULL,
    caller_id           VARCHAR(100),
    root                VARCHAR(64) NOT NULL,
    purpose             VARCHAR(50),
    ref                 VARCHAR(100),
    due                 VARCHAR(10) NOT NULL,
    state               VARCHAR(12) NOT NULL,
    pinned_model        VARCHAR(128),
    not_model           VARCHAR(128),
    follows_id          BIGINT,
    from_cache          BOOLEAN NOT NULL DEFAULT FALSE,
    request_hash        CHAR(64) NOT NULL,
    central_version_id  BIGINT,
    app_version_id      BIGINT,
    created_at          DATETIME(3) NOT NULL,
    started_at          DATETIME(3),
    ended_at            DATETIME(3),
    attempts            INT NOT NULL DEFAULT 0,
    model               VARCHAR(128),
    tier                VARCHAR(8),
    failure_kind        VARCHAR(20),
    failure             VARCHAR(1000),
    traffic_path        VARCHAR(255) NOT NULL,
    request_bytes       BIGINT NOT NULL DEFAULT 0,
    reply_bytes         BIGINT NOT NULL DEFAULT 0,
    -- What the answer from the cache would have taken
    cache_in            INT,
    cache_out           INT,
    pruned_at           DATETIME(3),
    CONSTRAINT uk_ai_job_caller UNIQUE ( app_id, caller_id ),
    KEY ix_ai_job_created ( created_at ),
    KEY ix_ai_job_state ( state ),
    KEY ix_ai_job_app ( app_id, created_at ),
    KEY ix_ai_job_hash ( request_hash, ended_at ),
    KEY ix_ai_job_ref ( ref )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE ai_attempt (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id              BIGINT NOT NULL,
    app_id              BIGINT NOT NULL,
    number              INT NOT NULL,
    model               VARCHAR(128) NOT NULL,
    model_id            VARCHAR(128) NOT NULL,
    gateway             VARCHAR(64) NOT NULL,
    tier                VARCHAR(8) NOT NULL,
    reason              VARCHAR(255) NOT NULL,
    outcome             VARCHAR(12) NOT NULL,
    failure_kind        VARCHAR(20),
    failure             VARCHAR(1000),
    started_at          DATETIME(3) NOT NULL,
    elapsed_ms          BIGINT,
    tokens_in           INT,
    tokens_cached       INT,
    tokens_out          INT,
    tokens_reasoning    INT,
    cost                DECIMAL(12,6),
    -- REPORTED by the gateway, or ESTIMATED from the price
    cost_source         VARCHAR(10),
    CONSTRAINT uk_ai_attempt UNIQUE ( job_id, number ),
    CONSTRAINT fk_ai_attempt_job FOREIGN KEY ( job_id ) REFERENCES ai_job ( id ),
    KEY ix_ai_attempt_started ( started_at ),
    KEY ix_ai_attempt_app ( app_id, started_at ),
    KEY ix_ai_attempt_model ( model, started_at ),
    KEY ix_ai_attempt_outcome ( outcome )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- What is left of pruned rows, so that costs stay right
CREATE TABLE usage_day (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    day             DATE NOT NULL,
    app_name        VARCHAR(64) NOT NULL,
    root            VARCHAR(64) NOT NULL,
    purpose         VARCHAR(50) NOT NULL,
    model           VARCHAR(128) NOT NULL,
    tier            VARCHAR(8) NOT NULL,
    requests        INT NOT NULL,
    failures        INT NOT NULL,
    tokens_in       BIGINT NOT NULL,
    tokens_out      BIGINT NOT NULL,
    cost            DECIMAL(14,6) NOT NULL,
    KEY ix_usage_day ( day )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE model_hold (
    -- A model, or a gateway with 'gateway:' before its name
    target          VARCHAR(140) PRIMARY KEY,
    kind            VARCHAR(20) NOT NULL,
    reason          VARCHAR(500) NOT NULL,
    until_at        DATETIME(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE audit_image (
    hash            CHAR(64) PRIMARY KEY,
    bytes           BIGINT NOT NULL,
    media_type      VARCHAR(64) NOT NULL,
    first_used_at   DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE ai_job_image (
    job_id          BIGINT NOT NULL,
    hash            CHAR(64) NOT NULL,
    PRIMARY KEY ( job_id, hash ),
    KEY ix_ai_job_image_hash ( hash )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- What people did: settings, keys, pruning, and looking at content
CREATE TABLE hub_event (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    at              DATETIME(3) NOT NULL,
    login_name      VARCHAR(64) NOT NULL,
    action          VARCHAR(40) NOT NULL,
    target          VARCHAR(255),
    detail          VARCHAR(1000),
    KEY ix_hub_event_at ( at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

-- One a day, for the forecast
CREATE TABLE storage_sample (
    day             DATE PRIMARY KEY,
    used_bytes      BIGINT NOT NULL,
    free_bytes      BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
