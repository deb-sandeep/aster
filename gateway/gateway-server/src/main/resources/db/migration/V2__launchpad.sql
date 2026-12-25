CREATE TABLE launchpad_setting (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    item_key      VARCHAR(255) NOT NULL,
    hidden        BOOLEAN NOT NULL,
    sort_order    INT NOT NULL,
    last_seen_at  DATETIME(3) NOT NULL,
    UNIQUE KEY uk_launchpad_item ( item_key )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin ;

CREATE TABLE external_link (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    section     VARCHAR(40) NOT NULL,
    name        VARCHAR(40) NOT NULL,
    icon        VARCHAR(64) NOT NULL,
    color       CHAR(7) NOT NULL,
    url         VARCHAR(512) NOT NULL,
    access      VARCHAR(16) NOT NULL,
    health_url  VARCHAR(512)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
