CREATE TABLE core_nvp_config (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    group_name   VARCHAR(128) NOT NULL,
    config_name  VARCHAR(128) NOT NULL,
    value        TEXT NOT NULL,
    description  VARCHAR(512),
    UNIQUE KEY uk_nvp ( group_name, config_name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE core_client_data (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    owner_id     BIGINT NOT NULL DEFAULT 0,
    cluster_name VARCHAR(256) NOT NULL,
    data_key     VARCHAR(128) NOT NULL,
    data_value   LONGTEXT NOT NULL,
    created_at   DATETIME(3) NOT NULL,
    updated_at   DATETIME(3) NOT NULL,
    UNIQUE KEY uk_client_data ( owner_id, cluster_name, data_key )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE core_job (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    job_name       VARCHAR(64) NOT NULL,
    state          LONGTEXT NOT NULL,
    updated_at     DATETIME(3) NOT NULL,
    UNIQUE KEY uk_job ( job_name )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;

CREATE TABLE core_job_run (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_name       VARCHAR(64) NOT NULL,
    trigger_type   VARCHAR(16) NOT NULL,
    triggered_by   VARCHAR(64),
    started_at     DATETIME(3) NOT NULL,
    ended_at       DATETIME(3),
    result         VARCHAR(16) NOT NULL,
    remarks        TEXT,
    stack_trace    MEDIUMTEXT,
    request_id     VARCHAR(32) NOT NULL,
    KEY ix_job_run ( job_name, started_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
