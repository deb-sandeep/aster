CREATE TABLE backup_result (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    kind         VARCHAR(32) NOT NULL,
    item         VARCHAR(64) NOT NULL,
    started_at   DATETIME(3) NOT NULL,
    ended_at     DATETIME(3) NOT NULL,
    success      BOOLEAN NOT NULL,
    bytes        BIGINT,
    files        INT,
    message      VARCHAR(1024),
    snapshot_id  VARCHAR(64),
    row_counts   MEDIUMTEXT,
    KEY ix_backup_result_item ( kind, item, started_at ),
    KEY ix_backup_result_started ( kind, started_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
